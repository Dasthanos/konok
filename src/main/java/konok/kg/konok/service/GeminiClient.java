package konok.kg.konok.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import konok.kg.konok.exception.AiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Один HTTP-запрос к Google Gemini, который возвращает JSON строго по нашей схеме.
 *
 * Запрос: POST /v1beta/models/{model}:generateContent, ключ в заголовке x-goog-api-key.
 * Схему ответа (JSON Schema) передаём в generationConfig.responseJsonSchema,
 * поэтому модель не может вернуть поля, которых мы не ждём.
 *
 * Любая проблема (нет ключа, 429, таймаут, кривой JSON) превращается в AiException:
 * вызывающий сервис ловит её и переходит в запасной режим.
 */
@Slf4j
@Component
public class GeminiClient {

    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta";
    private static final int MAX_ATTEMPTS = 2;
    private static final long RETRY_DELAY_MS = 500;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;

    public GeminiClient(RestClient.Builder restClientBuilder,
                        ObjectMapper objectMapper,
                        @Value("${ai.api-key:}") String apiKey,
                        @Value("${ai.model}") String model) {
        // Таймауты: на демо лучше быстро уйти в запасной режим, чем висеть минуту
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(20));

        this.restClient = restClientBuilder
                .baseUrl(BASE_URL)
                .requestFactory(requestFactory)
                .build();
        this.objectMapper = objectMapper;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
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
        return generateJson(systemPrompt, userText, jsonSchema, "MINIMAL");
    }

    /**
     * То же, но с выбором, сколько модели «размышлять» перед ответом:
     * MINIMAL (быстрее всего), LOW, MEDIUM, HIGH. Больше размышлений — точнее, но дольше.
     */
    public JsonNode generateJson(String systemPrompt, String userText, String jsonSchema, String thinkingLevel) {
        if (!isEnabled()) {
            throw new AiException("AI выключен: не задан AI_API_KEY");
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

        long started = System.currentTimeMillis();
        JsonNode response;
        try {
            response = postWithRetry(body);
        } catch (RestClientResponseException e) {
            // 400 — ошибка в запросе, 429 — лимит бесплатного тарифа, 5xx — проблемы у Google
            log.warn("Gemini ответил HTTP {}: {}", e.getStatusCode().value(), shorten(e.getResponseBodyAsString()));
            throw new AiException("AI недоступен (HTTP " + e.getStatusCode().value() + ")", e);
        } catch (ResourceAccessException e) {
            log.warn("Gemini не ответил вовремя или нет сети: {}", e.getMessage());
            throw new AiException("AI не ответил вовремя", e);
        } catch (RestClientException e) {
            log.warn("Ошибка запроса к Gemini: {}", e.getMessage());
            throw new AiException("Ошибка запроса к AI", e);
        }

        String text = extractText(response);
        JsonNode result = parseJson(stripCodeFence(text), "ответ AI");
        log.info("Gemini {} ответил за {} мс", model, System.currentTimeMillis() - started);
        return result;
    }

    /**
     * Отправляет запрос. Если Google ответил 5xx (например, 503 «model is experiencing high demand»),
     * один раз повторяет через полсекунды: такие сбои обычно мгновенные.
     * 4xx (неверный ключ, лимит 429) не повторяем — повтор не поможет.
     */
    private JsonNode postWithRetry(Map<String, Object> body) {
        for (int attempt = 1; ; attempt++) {
            try {
                return restClient.post()
                        .uri("/models/{model}:generateContent", model)
                        .header("x-goog-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body)
                        .retrieve()
                        .body(JsonNode.class);
            } catch (RestClientResponseException e) {
                if (!e.getStatusCode().is5xxServerError() || attempt >= MAX_ATTEMPTS) {
                    throw e;
                }
                log.info("Gemini ответил HTTP {}, повторяю через {} мс", e.getStatusCode().value(), RETRY_DELAY_MS);
                try {
                    Thread.sleep(RETRY_DELAY_MS);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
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
