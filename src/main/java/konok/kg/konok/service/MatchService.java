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

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Подбор гида по тексту туриста (POST /api/match).
 *
 * 1. AI разбирает текст в параметры: дни, бюджет, область, интересы.
 * 2. SQL отбирает гидов: pricePerDay * days <= budget и названные области (до 10, по рейтингу).
 * 3. AI ранжирует ТОЛЬКО этих гидов и пишет, почему каждый подходит.
 *
 * Шаг 1 делает TripParamsParser (общий с маршрутом /api/self-trip). Если текст не о поездке
 * по Кыргызстану («привет», «хочу в Париж»), гидов не ищем и отвечаем подсказкой в message.
 * Если AI недоступен, работает запасной режим: разбор регулярками и сортировка по интересам и рейтингу.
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
    /**
     * Обычно ранжирование занимает 1,5–4 с. Дольше 7 с — модель «зависла»: спрашиваем ещё раз,
     * повторный запрос часто отвечает за пару секунд.
     */
    private static final Duration RANK_TIMEOUT = Duration.ofSeconds(7);

    private static final String RANK_PROMPT = """
            Ты помогаешь туристу выбрать местного гида в Кыргызстане.
            Тебе дан запрос туриста (request), его параметры и список гидов из нашей базы (guides).
            Все гиды из списка уже подходят по бюджету и области.

            Отсортируй ВСЕХ гидов из списка от самого подходящего к наименее подходящему.
            Учитывай совпадение интересов туриста со specialties гида, языки, рейтинг и цену.
            Для каждого гида напиши reason: 1–2 коротких предложения, почему он подходит именно под этот запрос.
            Опирайся только на данные гида из списка (description, specialties, languages, rating, totalPrice).
            Ничего не придумывай: ни опыт, ни маршруты, ни цены, которых нет в данных.
            Будь честным. Если турист просит то, чего нет у гида (например, дайвинг, сёрфинг или нужный язык),
            не делай вид, что гид это предлагает: коротко скажи, что этого нет, и чем гид может быть полезен вместо этого.
            Если в запросе нет интересов, объясни выбор тем, что есть: рейтинг, языки, цена, чем гид занимается.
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
    private final TripParamsParser paramsParser;
    private final GuideProfileRepository guideRepository;
    private final ObjectMapper objectMapper;

    public MatchResponse match(String text) {
        long started = System.currentTimeMillis();

        // Шаг 1. Текст -> параметры (AI или регулярки)
        TripParamsParser.Result parsed = paramsParser.parse(text, DEFAULT_DAYS);
        TripParams params = parsed.params();
        boolean aiAvailable = parsed.aiWorked(); // если AI упал на разборе, второй вызов не делаем
        if (!parsed.isTrip()) {
            log.info("match: запрос не о поездке ({}), гидов не ищем ({} мс)", parsed.topic(),
                    System.currentTimeMillis() - started);
            return new MatchResponse(params, List.of(), TripMessages.offTopicMatch(parsed.topic(), text));
        }

        // Шаг 2. SQL-фильтр по бюджету и области
        List<GuideDto> candidates = findCandidates(params, parsed.regions());
        if (candidates.isEmpty()) {
            log.info("match: {} -> гидов нет ({} мс)", params, System.currentTimeMillis() - started);
            return new MatchResponse(params, List.of(), TripMessages.noGuides(text));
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

    // ---------- Шаг 2: SQL ----------

    /** @param regions названные туристом области; пусто — ищем по всей стране */
    private List<GuideDto> findCandidates(TripParams params, List<Region> regions) {
        // pricePerDay * days <= budget  <=>  pricePerDay <= budget / days (целые доллары)
        int maxPricePerDay = params.budget() == null ? Integer.MAX_VALUE : params.budget() / params.days();

        List<GuideProfile> guides = regions.isEmpty()
                ? guideRepository.findTop10ByPricePerDayLessThanEqualOrderByRatingDescIdAsc(maxPricePerDay)
                : guideRepository.findTop10ByRegionInAndPricePerDayLessThanEqualOrderByRatingDescIdAsc(regions, maxPricePerDay);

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
        JsonNode json = gemini.generateJson(prompt, userText, schema, RANK_THINKING, RANK_TIMEOUT);

        // Иногда (~1 раз из 6) модель возвращает правильные id, но reason = "" у всех. Переспрашиваем один раз.
        if (allReasonsEmpty(json)) {
            log.info("match: AI вернул пустые объяснения, спрашиваем ещё раз");
            json = gemini.generateJsonFresh(prompt, userText, schema, RANK_THINKING, RANK_TIMEOUT); // мимо кэша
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
        return TextLanguage.isRussian(text)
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
