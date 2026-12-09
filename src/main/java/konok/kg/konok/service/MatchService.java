package konok.kg.konok.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import konok.kg.konok.dto.GuideDto;
import konok.kg.konok.dto.MatchResponse;
import konok.kg.konok.dto.MatchedGuideDto;
import konok.kg.konok.dto.TripParams;
import konok.kg.konok.entity.GuideProfile;
import konok.kg.konok.entity.Region;
import konok.kg.konok.exception.AiException;
import konok.kg.konok.repository.GuideProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Подбор гида по тексту туриста (POST /api/match).
 *
 * 1. AI разбирает текст в параметры: дни, бюджет, область, интересы.
 * 2. SQL отбирает гидов: pricePerDay * days <= budget и нужная область (до 10, по рейтингу).
 * 3. AI ранжирует ТОЛЬКО этих гидов и пишет, почему каждый подходит.
 *
 * Если AI недоступен на шаге 1 или 3, работает запасной режим:
 * разбор регулярками (FallbackParser) и сортировка по совпадению интересов и рейтингу.
 * Транзакцию не держим: гиды грузятся одним запросом, а AI отвечает секунды.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MatchService {

    private static final int DEFAULT_DAYS = 3;
    private static final int MAX_REASON_LENGTH = 500;
    /** Для ранжирования даём модели немного подумать: с MINIMAL она иногда возвращает пустые reason. */
    private static final String RANK_THINKING = "LOW";
    static final String NO_GUIDES_MESSAGE = "Нет гидов в бюджете. Попробуйте увеличить бюджет или убрать регион.";

    private static final String PARSE_PROMPT = """
            Ты разбираешь запрос туриста о поездке по Кыргызстану в параметры. Верни JSON строго по схеме.

            days — сколько дней длится поездка. «неделя» = 7. Если срок не указан, null.
            budget — общий бюджет в долларах США, целое число. Ставь ТОЛЬКО если в тексте есть конкретная сумма.
              Слова «дёшево», «недорого», «эконом», «cheap», «budget trip» — это НЕ сумма, тогда null. Никогда не придумывай сумму.
            region — область Кыргызстана, один код. Ставь ТОЛЬКО если в тексте прямо названа область, город или место.
              Общие слова «горы», «озеро», «природа», «палатки» без названия места — это НЕ область, тогда null. Не угадывай.
              Места по областям:
              ISSYK_KUL: Иссык-Куль, Каракол, Чолпон-Ата, Джети-Огуз, Бостери, каньон Сказка;
              NARYN: Нарын, Сон-Куль, Кочкор, Таш-Рабат;
              CHUY: Бишкек, Ала-Арча, башня Бурана;
              TALAS: Талас;
              JALAL_ABAD: Джалал-Абад, Арсланбоб, Сары-Челек;
              OSH: Ош, Сулайман-Тоо, Узген, Алай, пик Ленина;
              BATKEN: Баткен.
            interests — только интересы, которые есть в тексте, коды из списка:
              horses — лошади, конные прогулки; yurts — юрты, ночёвка в юрте; trekking — походы, треккинг;
              lakes — озёра; mountains — горы, перевалы, ледники; culture — культура, традиции, кочевники;
              history — история, древности, Шёлковый путь; food — еда, кухня; photo — фотография;
              eagle_hunting — беркутчи, охота с птицами; jeep — джип-туры, внедорожники; ski — лыжи, сноуборд.
            Ничего не придумывай: чего нет в тексте, того нет в ответе.
            """;

    private static final String PARSE_SCHEMA = """
            {
              "type": "object",
              "properties": {
                "days":   {"type": ["integer", "null"], "minimum": 1, "maximum": 30},
                "budget": {"type": ["integer", "null"], "minimum": 1},
                "region": {"type": ["string", "null"],
                           "enum": ["CHUY", "ISSYK_KUL", "NARYN", "TALAS", "JALAL_ABAD", "OSH", "BATKEN", null]},
                "interests": {"type": "array",
                              "items": {"type": "string",
                                        "enum": ["horses", "yurts", "trekking", "lakes", "mountains", "culture",
                                                 "history", "food", "photo", "eagle_hunting", "jeep", "ski"]}}
              },
              "required": ["days", "budget", "region", "interests"]
            }
            """;

    private static final String RANK_PROMPT = """
            Ты помогаешь туристу выбрать местного гида в Кыргызстане.
            Тебе дан запрос туриста (request), его параметры и список гидов из нашей базы (guides).
            Все гиды из списка уже подходят по бюджету и области.

            Отсортируй ВСЕХ гидов из списка от самого подходящего к наименее подходящему.
            Учитывай совпадение интересов туриста со specialties гида, языки, рейтинг и цену.
            Для каждого гида напиши reason: 1–2 коротких предложения, почему он подходит именно под этот запрос.
            Опирайся только на данные гида из списка (description, specialties, languages, rating, totalPrice).
            Ничего не придумывай: ни опыт, ни маршруты, ни цены, которых нет в данных.
            Не пиши коды вроде trekking или eagle_hunting: называй интересы обычными словами.
            guideId бери только из списка.
            """;

    /** id подставляем в enum: так модель физически не может вернуть чужой id. */
    private static final String RANK_SCHEMA_TEMPLATE = """
            {
              "type": "object",
              "properties": {
                "ranking": {
                  "type": "array",
                  "items": {
                    "type": "object",
                    "properties": {
                      "guideId": {"type": "integer", "enum": %s},
                      "reason":  {"type": "string",
                                  "description": "1-2 sentences: why this guide fits the request. Never empty."}
                    },
                    "required": ["guideId", "reason"]
                  }
                }
              },
              "required": ["ranking"]
            }
            """;

    private final GeminiClient gemini;
    private final FallbackParser fallbackParser;
    private final GuideProfileRepository guideRepository;
    private final ObjectMapper objectMapper;

    public MatchResponse match(String text) {
        long started = System.currentTimeMillis();
        boolean aiAvailable = gemini.isEnabled();

        // Шаг 1. Текст -> параметры
        TripParams params = null;
        if (aiAvailable) {
            try {
                params = parseWithAi(text);
            } catch (AiException e) {
                log.warn("match: AI-разбор не удался ({}), дальше без AI", e.getMessage());
                aiAvailable = false; // не тратим время на второй вызов, если первый упал
            }
        }
        if (params == null) {
            params = fallbackParser.parse(text);
        }
        if (params.days() == null) {
            params = params.withDays(DEFAULT_DAYS);
        }

        // Шаг 2. SQL-фильтр по бюджету и области
        List<GuideDto> candidates = findCandidates(params);
        if (candidates.isEmpty()) {
            log.info("match: {} -> гидов нет ({} мс)", params, System.currentTimeMillis() - started);
            return new MatchResponse(params, List.of(), NO_GUIDES_MESSAGE);
        }

        // Шаг 3. Ранжирование и объяснения
        List<MatchedGuideDto> ranked = null;
        if (aiAvailable) {
            try {
                ranked = rankWithAi(text, params, candidates);
            } catch (AiException e) {
                log.warn("match: AI-ранжирование не удалось ({}), сортируем без AI", e.getMessage());
                aiAvailable = false;
            }
        }
        if (ranked == null) {
            ranked = rankWithoutAi(params, candidates);
        }

        log.info("match: {} -> {} гидов, режим {}, {} мс",
                params, ranked.size(), aiAvailable ? "AI" : "без AI", System.currentTimeMillis() - started);
        return new MatchResponse(params, ranked, null);
    }

    // ---------- Шаг 1: разбор текста ----------

    private TripParams parseWithAi(String text) {
        JsonNode json = gemini.generateJson(PARSE_PROMPT, text, PARSE_SCHEMA);

        // Модели доверяем, но проверяем: всё, что вне допустимых значений, считаем «не указано»
        Integer days = intInRange(json.path("days"), 1, 30);
        Integer budget = intInRange(json.path("budget"), 1, 1_000_000);
        Region region = parseRegion(json.path("region"));
        List<String> interests = new ArrayList<>();
        json.path("interests").forEach(node -> interests.add(node.asText()));

        return new TripParams(days, budget, region, Interests.clean(interests));
    }

    private static Integer intInRange(JsonNode node, int min, int max) {
        if (!node.isNumber()) {
            return null;
        }
        int value = node.asInt();
        return value >= min && value <= max ? value : null;
    }

    private static Region parseRegion(JsonNode node) {
        if (!node.isTextual()) {
            return null;
        }
        try {
            return Region.valueOf(node.asText());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // ---------- Шаг 2: SQL ----------

    private List<GuideDto> findCandidates(TripParams params) {
        // pricePerDay * days <= budget  <=>  pricePerDay <= budget / days (целые доллары)
        int maxPricePerDay = params.budget() == null ? Integer.MAX_VALUE : params.budget() / params.days();

        List<GuideProfile> guides = params.region() == null
                ? guideRepository.findTop10ByPricePerDayLessThanEqualOrderByRatingDesc(maxPricePerDay)
                : guideRepository.findTop10ByRegionAndPricePerDayLessThanEqualOrderByRatingDesc(params.region(), maxPricePerDay);

        return guides.stream().map(GuideDto::from).toList();
    }

    // ---------- Шаг 3: ранжирование ----------

    /** Короткая карточка гида для промпта: только то, на что AI можно опираться. */
    private record GuideForAi(Long id, String name, Region region, List<String> specialties, List<String> languages,
                              int pricePerDay, int totalPrice, double rating, int reviewsCount, String description) {
    }

    private List<MatchedGuideDto> rankWithAi(String text, TripParams params, List<GuideDto> candidates) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("request", text);
        input.put("params", params);
        input.put("guides", candidates.stream()
                .map(g -> new GuideForAi(g.id(), g.name(), g.region(), g.specialties(), g.languages(),
                        g.pricePerDay(), g.pricePerDay() * params.days(), g.rating(), g.reviewsCount(), g.description()))
                .toList());

        List<Long> ids = candidates.stream().map(GuideDto::id).toList();
        String prompt = RANK_PROMPT + "\n" + languageRule(text);
        String userText = toJson(input);
        String schema = RANK_SCHEMA_TEMPLATE.formatted(ids);
        JsonNode json = gemini.generateJson(prompt, userText, schema, RANK_THINKING);

        // Иногда (~1 раз из 6) модель возвращает правильные id, но reason = "" у всех. Переспрашиваем один раз.
        if (allReasonsEmpty(json)) {
            log.info("match: AI вернул пустые объяснения, спрашиваем ещё раз");
            json = gemini.generateJson(prompt, userText, schema, RANK_THINKING);
        }

        // Берём гидов в порядке AI. remove() отбрасывает чужие id и повторы.
        Map<Long, GuideDto> left = new LinkedHashMap<>();
        candidates.forEach(g -> left.put(g.id(), g));

        List<MatchedGuideDto> result = new ArrayList<>();
        for (JsonNode item : json.path("ranking")) {
            GuideDto guide = left.remove(item.path("guideId").asLong(-1));
            if (guide == null) {
                continue;
            }
            String reason = item.path("reason").asText("").strip();
            if (reason.isEmpty()) {
                reason = templateReason(guide, params);
            } else if (reason.length() > MAX_REASON_LENGTH) {
                reason = reason.substring(0, MAX_REASON_LENGTH) + "…";
            }
            result.add(matched(guide, params, reason));
        }

        // Если AI кого-то пропустил, всё равно показываем, в конце списка
        if (!left.isEmpty()) {
            log.info("match: AI пропустил гидов {}, добавляем их в конец", left.keySet());
            left.values().forEach(g -> result.add(matched(g, params, templateReason(g, params))));
        }
        return result;
    }

    private static boolean allReasonsEmpty(JsonNode json) {
        for (JsonNode item : json.path("ranking")) {
            if (!item.path("reason").asText("").isBlank()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Правило языка для объяснений. Описания гидов на русском, и на расплывчатое
     * «пиши на языке запроса» модель иногда отвечает по-русски на английский текст.
     * Поэтому называем язык прямо: есть кириллица — русский, нет — английский.
     */
    private static String languageRule(String text) {
        boolean hasCyrillic = text.codePoints()
                .anyMatch(cp -> Character.UnicodeBlock.of(cp) == Character.UnicodeBlock.CYRILLIC);
        return hasCyrillic
                ? "Все reason пиши на русском языке."
                : "All reason texts MUST be written in English, even though the guide data is in Russian. "
                  + "Write guide names in Latin letters.";
    }

    /** Запасной режим: сначала больше совпавших интересов, потом выше рейтинг. */
    private List<MatchedGuideDto> rankWithoutAi(TripParams params, List<GuideDto> candidates) {
        return candidates.stream()
                .sorted(Comparator.comparingInt((GuideDto g) -> matchedInterests(g, params).size()).reversed()
                        .thenComparing(Comparator.comparingDouble(GuideDto::rating).reversed()))
                .map(g -> matched(g, params, templateReason(g, params)))
                .toList();
    }

    /** Объяснение по шаблону, когда AI не помог. */
    private static String templateReason(GuideDto g, TripParams params) {
        List<String> common = matchedInterests(g, params);
        StringBuilder sb = new StringBuilder();
        if (!common.isEmpty()) {
            sb.append("Совпадает с вашими интересами: ").append(Interests.labels(common)).append(". ");
        } else {
            sb.append("Специализация: ").append(Interests.labels(g.specialties())).append(". ");
        }
        sb.append("Рейтинг ").append(g.rating()).append(" (отзывов: ").append(g.reviewsCount()).append("). ");
        sb.append(params.days()).append(" дн. — $").append(g.pricePerDay() * params.days());
        if (params.budget() != null) {
            sb.append(", в рамках бюджета $").append(params.budget());
        }
        return sb.append('.').toString();
    }

    private static List<String> matchedInterests(GuideDto g, TripParams params) {
        return g.specialties().stream().filter(params.interests()::contains).toList();
    }

    private static MatchedGuideDto matched(GuideDto guide, TripParams params, String reason) {
        return new MatchedGuideDto(guide, guide.pricePerDay() * params.days(), reason);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Не удалось собрать JSON для AI", e);
        }
    }
}
