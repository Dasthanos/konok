package konok.kg.konok.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import konok.kg.konok.exception.AiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Один HTTP-запрос к Google Gemini, который возвращает JSON строго по нашей схеме.
 *
 * Запрос: POST /v1beta/models/{model}:generateContent, ключ в заголовке x-goog-api-key.
 * Схему ответа (JSON Schema) передаём в generationConfig.responseJsonSchema,
 * поэтому модель не может вернуть поля, которых мы не ждём.
 *
 * Надёжность (бесплатный тариф часто перегружен):
 * - две модели: основная (AI_MODEL) и запасная (AI_FALLBACK_MODEL). У каждой свой лимит запросов
 *   в минуту и своя очередь у Google. Если модель ответила 429/503, не ответила вовремя
 *   или вернула мусор, сразу спрашиваем другую;
 * - модель, которая только что сбоила, минуту «отдыхает»: её спрашивают второй, а не первой,
 *   чтобы каждый запрос не ждал заведомый отказ. Если у модели кончился суточный лимит
 *   (у gemini-3.5-flash на бесплатном тарифе всего 20 запросов в день), она отдыхает час;
 * - до трёх попыток: основная → запасная → основная. Третья — только если первые две отказали быстро
 *   (503 «перегружен» обычно проходит через секунду); если уже ждали полный таймаут, больше не пробуем;
 * - таймауты короткие: на демо лучше быстро спросить другую модель, чем висеть полминуты.
 *
 * Кэш: удачные ответы храним в памяти 6 часов. Ключ — весь запрос целиком
 * (промпт, текст, данные из базы, схема), поэтому устаревший ответ не вернётся:
 * поменялась цена или рейтинг гида — поменялся и ключ.
 *
 * Если не помогла ни одна модель — AiException: вызывающий сервис ловит её и работает без AI.
 */
@Slf4j
@Component
public class GeminiClient {

    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta";
    /** Быстрый разбор текста (MINIMAL) обычно занимает ~1 с. */
    static final Duration FAST_TIMEOUT = Duration.ofSeconds(5);
    /** Сколько модель после сбоя спрашивается второй, а не первой. */
    private static final Duration COOLDOWN = Duration.ofSeconds(60);
    /** Кончился суточный лимит: раньше чем через час пробовать нет смысла. */
    private static final Duration DAILY_LIMIT_COOLDOWN = Duration.ofHours(1);
    private static final Duration CACHE_TTL = Duration.ofHours(6);
    private static final int CACHE_MAX_ENTRIES = 500;

    private record CachedAnswer(JsonNode json, Instant expiresAt) {
    }

    private final Map<String, CachedAnswer> cache = new ConcurrentHashMap<>();
    /** Свой клиент на каждый таймаут: в SimpleClientHttpRequestFactory таймаут задаётся при создании. */
    private final Map<Duration, RestClient> clients = new ConcurrentHashMap<>();
    /** Модель → до какого момента она «отдыхает» после сбоя. */
    private final Map<String, Instant> restingUntil = new ConcurrentHashMap<>();
    private final RestClient.Builder restClientBuilder;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;
    private final String fallbackModel;

    @Autowired
    public GeminiClient(RestClient.Builder restClientBuilder,
                        ObjectMapper objectMapper,
                        @Value("${ai.api-key:}") String apiKey,
                        @Value("${ai.model}") String model,
                        @Value("${ai.fallback-model:}") String fallbackModel) {
        this.restClientBuilder = restClientBuilder;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        this.fallbackModel = fallbackModel == null ? "" : fallbackModel.trim();
    }

    /** Без запасной модели (для тестов). */
    public GeminiClient(RestClient.Builder restClientBuilder, ObjectMapper objectMapper, String apiKey, String model) {
        this(restClientBuilder, objectMapper, apiKey, model, "");
    }

    private RestClient client(Duration readTimeout) {
        return clients.computeIfAbsent(readTimeout, timeout -> {
            SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
            requestFactory.setConnectTimeout(Duration.ofSeconds(5));
            requestFactory.setReadTimeout(timeout);
            // clone(): из одного builder собираем клиенты с разными таймаутами
            return restClientBuilder.clone()
                    .baseUrl(BASE_URL)
                    .requestFactory(requestFactory)
                    .build();
        });
    }

    /** true, если ключ задан и AI можно вызывать. */
    public boolean isEnabled() {
        return !apiKey.isEmpty();
    }

    /**
     * Спрашивает модель и возвращает её ответ как JSON.
     *
     * @param systemPrompt правила для модели (что делать, чего нельзя)
     * @param userText     текст туриста или данные из базы
     * @param jsonSchema   JSON Schema ответа текстом, например """{"type":"object", ...}"""
     * @throws AiException если AI недоступен или ответил не по схеме
     */
    public JsonNode generateJson(String systemPrompt, String userText, String jsonSchema) {
        // MINIMAL: модель почти не «размышляет», отвечает быстрее (~0,7 с вместо ~1,1 с)
        return generateJson(systemPrompt, userText, jsonSchema, "MINIMAL", FAST_TIMEOUT);
    }

    /**
     * То же, но с выбором, сколько модели «размышлять» перед ответом:
     * MINIMAL (быстрее всего), LOW, MEDIUM, HIGH. Больше размышлений — точнее, но дольше.
     *
     * @param timeout сколько ждать ответа одной модели. Не дождались — спрашиваем другую.
     */
    public JsonNode generateJson(String systemPrompt, String userText, String jsonSchema, String thinkingLevel,
                                 Duration timeout) {
        return generate(systemPrompt, userText, jsonSchema, thinkingLevel, timeout, true);
    }

    /**
     * Как generateJson, но мимо кэша. Нужен для повтора, когда прошлый ответ не подошёл
     * (например, модель вернула пустые объяснения). Новый ответ заменит старый в кэше.
     */
    public JsonNode generateJsonFresh(String systemPrompt, String userText, String jsonSchema, String thinkingLevel,
                                      Duration timeout) {
        return generate(systemPrompt, userText, jsonSchema, thinkingLevel, timeout, false);
    }

    private JsonNode generate(String systemPrompt, String userText, String jsonSchema, String thinkingLevel,
                              Duration timeout, boolean useCache) {
        if (!isEnabled()) {
            throw new AiException("AI выключен: не задан AI_API_KEY");
        }

        String key = cacheKey(model, thinkingLevel, systemPrompt, userText, jsonSchema);
        if (useCache) {
            CachedAnswer hit = cache.get(key);
            if (hit != null && hit.expiresAt().isAfter(Instant.now())) {
                log.info("Gemini: ответ из кэша, запрос к AI не нужен");
                return hit.json().deepCopy();
            }
        }

        Map<String, Object> body = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))),
                "contents", List.of(Map.of(
                        "role", "user",
                        "parts", List.of(Map.of("text", userText)))),
                "generationConfig", Map.of(
                        "responseMimeType", "application/json",
                        "responseJsonSchema", parseJson(jsonSchema, "схема ответа"),
                        "thinkingConfig", Map.of("thinkingLevel", thinkingLevel)));
        RestClient client = client(timeout);

        List<String> models = modelsInOrder();
        AiException lastError = null;
        long startedAll = System.currentTimeMillis();
        for (int i = 0; i < models.size(); i++) {
            if (i == 2 && System.currentTimeMillis() - startedAll >= timeout.toMillis()) {
                break; // две попытки уже заняли целый таймаут: третья сделала бы ответ слишком долгим
            }
            String m = models.get(i);
            if (i > 0 && (i == 2 || m.equals(models.get(i - 1)))) {
                pause(500L * i); // перед повтором даём Google передохнуть: 0,5 с, потом 1 с
            }
            long started = System.currentTimeMillis();
            Duration rest = COOLDOWN;
            try {
                // Тело читаем строкой и разбираем сами: так не зависим от Content-Type в ответе
                String raw = client.post()
                        .uri("/models/{model}:generateContent", m)
                        .header("x-goog-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body)
                        .retrieve()
                        .body(String.class);
                if (raw == null || raw.isBlank()) {
                    throw new AiException("AI вернул пустое тело ответа");
                }
                JsonNode result = parseJson(stripCodeFence(extractText(parseJson(raw, "ответ Gemini"))), "ответ AI");
                log.info("Gemini {} ответил за {} мс", m, System.currentTimeMillis() - started);
                restingUntil.remove(m);
                remember(key, result);
                return result.deepCopy();
            } catch (RestClientResponseException e) {
                // 400 — ошибка в запросе, 429 — лимит бесплатного тарифа, 5xx — перегрузка у Google
                lastError = new AiException("AI недоступен (HTTP " + e.getStatusCode().value() + ")", e);
                logFailure(m, describe(e));
                if (isDailyLimit(e)) {
                    rest = DAILY_LIMIT_COOLDOWN;
                }
            } catch (RestClientException e) {
                // сюда же попадает таймаут: и до ответа, и посреди чтения тела
                long ms = System.currentTimeMillis() - started;
                if (isTimeout(e)) {
                    lastError = new AiException("AI не ответил вовремя", e);
                    logFailure(m, "не ответил за " + ms + " мс");
                } else {
                    lastError = new AiException("Ошибка запроса к AI", e);
                    logFailure(m, "ошибка через " + ms + " мс: " + e.getMessage());
                }
            } catch (AiException e) {
                // пустой ответ или кривой JSON от этой модели: другая может справиться
                lastError = e;
                logFailure(m, e.getMessage());
            }
            restingUntil.put(m, Instant.now().plus(rest));
        }
        throw lastError;
    }

    /**
     * Порядок попыток. Обычно: основная → запасная → основная.
     * Основная недавно сбоила: запасная → основная → основная.
     * Запасной нет или она сама отдыхает: основная трижды.
     */
    private List<String> modelsInOrder() {
        Instant now = Instant.now();
        if (fallbackModel.isEmpty() || fallbackModel.equals(model) || isResting(fallbackModel, now)) {
            return List.of(model, model, model);
        }
        return isResting(model, now)
                ? List.of(fallbackModel, model, model)
                : List.of(model, fallbackModel, model);
    }

    /** 429 бывает за минутный лимит и за суточный. Суточный Google называет «per day». */
    private static boolean isDailyLimit(RestClientResponseException e) {
        String body = e.getResponseBodyAsString();
        return e.getStatusCode().value() == 429 && (body.contains("per day") || body.contains("PerDay"));
    }

    private boolean isResting(String m, Instant now) {
        Instant until = restingUntil.get(m);
        return until != null && now.isBefore(until);
    }

    /** Таймаут может прийти обёрнутым в несколько исключений: ищем его по всей цепочке причин. */
    private static boolean isTimeout(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof SocketTimeoutException || t instanceof HttpTimeoutException) {
                return true;
            }
        }
        return false;
    }

    private static void logFailure(String model, String what) {
        log.warn("Gemini {}: {}", model, what);
    }

    /** Короткое описание ошибки для лога. Для 429 Google пишет, какой лимит кончился. */
    private static String describe(RestClientResponseException e) {
        String body = e.getResponseBodyAsString();
        if (e.getStatusCode().value() == 429) {
            int at = body.indexOf("Quota exceeded");
            return "HTTP 429, кончился лимит бесплатного тарифа. " + shorten(at >= 0 ? body.substring(at) : body);
        }
        return "HTTP " + e.getStatusCode().value() + ": " + shorten(body);
    }

    private static void pause(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    private void remember(String key, JsonNode json) {
        if (cache.size() >= CACHE_MAX_ENTRIES) {
            Instant now = Instant.now();
            cache.values().removeIf(a -> a.expiresAt().isBefore(now));
            if (cache.size() >= CACHE_MAX_ENTRIES) {
                cache.clear(); // для MVP проще очистить всё, чем считать, какой ответ самый старый
            }
        }
        cache.put(key, new CachedAnswer(json, Instant.now().plus(CACHE_TTL)));
    }

    /** SHA-256 от всех частей запроса: короткий ключ вместо длинных промптов. */
    private static String cacheKey(String... parts) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            for (String part : parts) {
                sha.update(part.getBytes(StandardCharsets.UTF_8));
                sha.update((byte) 0); // разделитель, чтобы "ab"+"c" и "a"+"bc" дали разные ключи
            }
            return HexFormat.of().formatHex(sha.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 недоступен", e);
        }
    }

    /**
     * Текст ответа лежит в candidates[0].content.parts[].text.
     * Части с thought=true — это «размышления» модели, их пропускаем.
     */
    private String extractText(JsonNode response) {
        JsonNode candidate = response == null ? null : response.path("candidates").path(0);
        if (candidate == null || candidate.isMissingNode()) {
            String reason = response == null ? "пустой ответ" : response.path("promptFeedback").path("blockReason").asText("нет candidates");
            throw new AiException("AI не вернул ответ: " + reason);
        }

        StringBuilder text = new StringBuilder();
        for (JsonNode part : candidate.path("content").path("parts")) {
            if (!part.path("thought").asBoolean(false) && part.has("text")) {
                text.append(part.get("text").asText());
            }
        }
        if (text.isEmpty()) {
            throw new AiException("AI вернул пустой ответ (finishReason=" + candidate.path("finishReason").asText("?") + ")");
        }
        return text.toString();
    }

    /** На всякий случай снимаем обёртку ```json ... ```, если модель её добавила. */
    private static String stripCodeFence(String text) {
        String t = text.strip();
        if (t.startsWith("```")) {
            int firstNewLine = t.indexOf('\n');
            int lastFence = t.lastIndexOf("```");
            if (firstNewLine > 0 && lastFence > firstNewLine) {
                t = t.substring(firstNewLine + 1, lastFence).strip();
            }
        }
        return t;
    }

    private JsonNode parseJson(String json, String what) {
        try {
            return objectMapper.readTree(json);
        } catch (JsonProcessingException e) {
            throw new AiException("Некорректный JSON: " + what, e);
        }
    }

    private static String shorten(String s) {
        if (s == null) return "";
        String oneLine = s.replaceAll("\\s+", " ");
        return oneLine.length() > 300 ? oneLine.substring(0, 300) + "…" : oneLine;
    }
}
