package konok.kg.konok.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import konok.kg.konok.dto.PlaceDto;
import konok.kg.konok.dto.SelfTripResponse;
import konok.kg.konok.dto.TripDayDto;
import konok.kg.konok.dto.TripParams;
import konok.kg.konok.dto.TripStopDto;
import konok.kg.konok.entity.Place;
import konok.kg.konok.entity.Region;
import konok.kg.konok.exception.AiException;
import konok.kg.konok.repository.PlaceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Маршрут «Самостоятельно» (POST /api/self-trip).
 *
 * 1. Текст -> параметры (тот же TripParamsParser, что и в подборе гида).
 * 2. Из базы берём места названных областей (или все места, если не названа ни одна).
 * 3. AI раскладывает ТОЛЬКО эти места по дням. Бэкенд проверяет каждый placeId
 *    и подставляет полные данные места из базы (координаты, promoted).
 *
 * Если AI недоступен: берём места области, которые лучше подходят под интересы,
 * выстраиваем цепочкой «к ближайшему» и делим поровну по дням.
 *
 * Если текст не о поездке по Кыргызстану («привет», «хочу в Париж»), маршрут не строим:
 * days пустой, в message подсказка, как описать поездку.
 *
 * Названия дней, советы и подсказки пишем на языке lang (ru / en / ky), который прислал клиент.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SelfTripService {

    private static final int DEFAULT_DAYS = 3;
    /** Больше 14 дней не строим: ответ AI стал бы слишком длинным и медленным. */
    private static final int MAX_DAYS = 14;
    private static final int FALLBACK_PLACES_PER_DAY = 3;
    private static final int MAX_NOTE_LENGTH = 300;
    private static final int MAX_TITLE_LENGTH = 80;
    private static final String ROUTE_THINKING = "LOW";

    /** Какие типы мест подходят под интерес. Нужно только запасному режиму. */
    private static final Map<String, Set<String>> INTEREST_TYPES = Map.ofEntries(
            Map.entry("horses", Set.of("yurt_camp", "nature")),
            Map.entry("yurts", Set.of("yurt_camp")),
            Map.entry("trekking", Set.of("mountain", "nature", "waterfall", "canyon")),
            Map.entry("lakes", Set.of("lake")),
            Map.entry("mountains", Set.of("mountain", "canyon")),
            Map.entry("culture", Set.of("culture", "city", "yurt_camp")),
            Map.entry("history", Set.of("history")),
            Map.entry("food", Set.of("food")),
            Map.entry("photo", Set.of("canyon", "lake", "waterfall")),
            Map.entry("eagle_hunting", Set.of("culture")),
            Map.entry("jeep", Set.of("mountain", "canyon")),
            Map.entry("ski", Set.of("mountain")));

    private static final String ROUTE_PROMPT = """
            Ты составляешь маршрут самостоятельной поездки по Кыргызстану.
            Тебе дан запрос туриста (request), число дней (days), его интересы (interests)
            и список мест из нашей базы (places) с координатами lat/lng.

            Составь план ровно на days дней.
            Используй ТОЛЬКО места из списка, placeId бери только из списка. Каждое место — не больше одного раза.
            В день 1–4 места, обычно 2–3. Места одного дня должны быть рядом друг с другом (смотри lat/lng),
            а дни выстраивай так, чтобы не возвращаться назад.
            В первую очередь бери места, которые подходят под запрос и интересы туриста.
            Если область не указана, выбери одну-две соседние области, а не места по всей стране.
            Если мест не хватает на все дни, оставшиеся дни сделай свободными: places пустой, title «Свободный день».
            title — короткое название дня, 2–5 слов, например «Южный берег Иссык-Куля».
            note — одно короткое предложение с практическим советом к месту: когда лучше приехать,
            что посмотреть, сколько времени заложить. Опирайся на description места.
            Не придумывай цены, расписания и факты, которых нет в description.
            """;

    /** id мест подставляем в enum: так модель не может вернуть место не из базы. */
    private static final String ROUTE_SCHEMA_TEMPLATE = """
            {
              "type": "object",
              "properties": {
                "days": {
                  "type": "array",
                  "minItems": %1$d,
                  "maxItems": %1$d,
                  "items": {
                    "type": "object",
                    "properties": {
                      "title":  {"type": "string"},
                      "places": {
                        "type": "array",
                        "maxItems": 4,
                        "items": {
                          "type": "object",
                          "properties": {
                            "placeId": {"type": "integer", "enum": %2$s},
                            "note":    {"type": "string",
                                        "description": "One short practical tip about this place. Never empty."}
                          },
                          "required": ["placeId", "note"]
                        }
                      }
                    },
                    "required": ["title", "places"]
                  }
                }
              },
              "required": ["days"]
            }
            """;

    private final GeminiClient gemini;
    private final TripParamsParser paramsParser;
    private final PlaceRepository placeRepository;
    private final ObjectMapper objectMapper;

    public SelfTripResponse build(String text, Lang lang) {
        long started = System.currentTimeMillis();

        // Шаг 1. Текст -> параметры
        TripParamsParser.Result parsed = paramsParser.parse(text, DEFAULT_DAYS);
        TripParams params = parsed.params();
        if (!parsed.isTrip()) {
            log.info("self-trip: запрос не о поездке ({}), маршрут не строим ({} мс)", parsed.topic(),
                    System.currentTimeMillis() - started);
            return new SelfTripResponse(params, List.of(), TripMessages.offTopicRoute(parsed.topic(), lang));
        }
        if (params.days() > MAX_DAYS) {
            params = params.withDays(MAX_DAYS);
        }

        // Шаг 2. Места из базы: из названных областей или, если не названо ни одной, все
        List<Region> regions = parsed.regions();
        List<Place> places = regions.isEmpty()
                ? placeRepository.findAllByOrderByIdAsc()
                : placeRepository.findByRegionInOrderByIdAsc(regions);

        // Шаг 3. Маршрут
        List<TripDayDto> days = null;
        boolean aiUsed = parsed.aiWorked(); // если AI упал на разборе, второй вызов не делаем
        if (aiUsed && !places.isEmpty()) {
            try {
                days = routeWithAi(text, params, places, lang);
            } catch (AiException e) {
                log.warn("self-trip: AI-маршрут не удался ({}), строим без AI", e.getMessage());
            }
        }
        if (days == null) {
            aiUsed = false;
            days = routeWithoutAi(params, places, regions.isEmpty(), lang);
        }

        log.info("self-trip: {} -> {} дн., {} мест, режим {}, {} мс", params, days.size(),
                days.stream().mapToInt(d -> d.places().size()).sum(), aiUsed ? "AI" : "без AI",
                System.currentTimeMillis() - started);
        return new SelfTripResponse(params, days, null);
    }

    // ---------- AI ----------

    /** Короткая карточка места для промпта. */
    private record PlaceForAi(Long id, String name, Region region, String type, double lat, double lng,
                              String description) {
    }

    private List<TripDayDto> routeWithAi(String text, TripParams params, List<Place> places, Lang lang) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("request", text);
        input.put("days", params.days());
        input.put("interests", Interests.labels(params.interests()));
        input.put("places", places.stream()
                .map(p -> new PlaceForAi(p.getId(), p.getName(), p.getRegion(), p.getType(),
                        round2(p.getLat()), round2(p.getLng()), p.getDescription()))
                .toList());

        List<Long> ids = places.stream().map(Place::getId).toList();
        String schema = ROUTE_SCHEMA_TEMPLATE.formatted(params.days(), ids);
        String prompt = ROUTE_PROMPT + "\n" + languageRule(lang);
        String userText = toJson(input);
        // Чем больше дней, тем длиннее ответ: 3–7 дней ~3–5 с, 14 дней дольше. Ждём 6 с + 1 с на день, но не больше 18 с.
        Duration timeout = Duration.ofSeconds(Math.min(6 + params.days(), 18));
        JsonNode json = gemini.generateJson(prompt, userText, schema, ROUTE_THINKING, timeout);

        // Модель иногда возвращает места, но с пустыми советами (note = ""). Переспрашиваем один раз, мимо кэша.
        if (allNotesEmpty(json)) {
            log.info("self-trip: AI вернул пустые советы, спрашиваем ещё раз");
            json = gemini.generateJsonFresh(prompt, userText, schema, ROUTE_THINKING, timeout);
        }

        // Проверяем ответ: только места из списка, без повторов, не больше days дней
        Map<Long, Place> byId = places.stream().collect(Collectors.toMap(Place::getId, Function.identity()));
        Set<Long> used = new HashSet<>();
        List<TripDayDto> days = new ArrayList<>();
        for (JsonNode dayNode : json.path("days")) {
            if (days.size() == params.days()) {
                break;
            }
            List<TripStopDto> stops = new ArrayList<>();
            for (JsonNode stop : dayNode.path("places")) {
                Place place = byId.get(stop.path("placeId").asLong(-1));
                if (place == null || !used.add(place.getId())) {
                    continue;
                }
                stops.add(new TripStopDto(PlaceDto.from(place), cut(stop.path("note").asText(""), MAX_NOTE_LENGTH)));
            }
            // День без мест — свободный: название ставим сами, чтобы оно точно было на языке lang
            String title = stops.isEmpty() ? freeDayTitle(lang) : cut(dayNode.path("title").asText(""), MAX_TITLE_LENGTH);
            if (title == null) {
                title = titleFromPlaces(stops);
            }
            days.add(new TripDayDto(days.size() + 1, title, stops));
        }

        if (used.isEmpty()) {
            throw new AiException("AI не вернул ни одного места");
        }
        // Если AI вернул меньше дней, чем просили, добавляем свободные
        while (days.size() < params.days()) {
            days.add(new TripDayDto(days.size() + 1, freeDayTitle(lang), List.of()));
        }
        return days;
    }

    private static boolean allNotesEmpty(JsonNode json) {
        for (JsonNode day : json.path("days")) {
            for (JsonNode stop : day.path("places")) {
                if (!stop.path("note").asText("").isBlank()) {
                    return false;
                }
            }
        }
        return true;
    }

    private static String languageRule(Lang lang) {
        return switch (lang) {
            case RU -> "Все title и note пиши на русском языке, даже если запрос на другом языке.";
            case EN -> "All title and note texts MUST be written in English, even though the place data is in Russian. "
                       + "Write place names in Latin letters.";
            case KY -> "Все title и note пиши на кыргызском языке (кыргыз тилинде), даже если запрос и данные мест "
                       + "на русском. Не вставляй русские слова, переводи их: озеро — көл, ущелье — капчыгай, "
                       + "водопад — шаркыратма, юрта — боз үй, Иссык-Куль — Ысык-Көл. Не путай кыргызский с казахским.";
        };
    }

    // ---------- Запасной режим ----------

    /**
     * Без AI: места названных областей (если не названа ни одна — область, где больше всего мест под интересы),
     * берём до 3 мест на день, сначала подходящие под интересы, и выстраиваем их в цепочку по карте.
     */
    private List<TripDayDto> routeWithoutAi(TripParams params, List<Place> places, boolean anyRegion, Lang lang) {
        List<Place> pool = anyRegion ? bestRegionPlaces(places, params.interests()) : places;

        int limit = Math.min(pool.size(), params.days() * FALLBACK_PLACES_PER_DAY);
        List<Place> chosen = inTravelOrder(pool.stream()
                .sorted(Comparator.comparingInt((Place p) -> score(p, params.interests())).reversed()
                        .thenComparing(Place::getId))
                .limit(limit)
                .toList());

        // Делим поровну: при 7 местах на 3 дня получится 2 + 2 + 3
        List<TripDayDto> days = new ArrayList<>();
        int d = params.days();
        for (int i = 0; i < d; i++) {
            List<TripStopDto> stops = chosen.subList(i * chosen.size() / d, (i + 1) * chosen.size() / d).stream()
                    .map(p -> new TripStopDto(PlaceDto.from(p), null))
                    .toList();
            String title = stops.isEmpty() ? freeDayTitle(lang) : titleFromPlaces(stops);
            days.add(new TripDayDto(i + 1, title, stops));
        }
        return days;
    }

    /**
     * Порядок объезда: начинаем с самого западного места и каждый раз едем к ближайшему
     * из оставшихся. Так соседние места попадают в один день, а маршрут не прыгает с берега на берег.
     */
    private static List<Place> inTravelOrder(List<Place> places) {
        List<Place> left = new ArrayList<>(places);
        List<Place> route = new ArrayList<>();
        Place current = left.stream().min(Comparator.comparingDouble(Place::getLng)).orElse(null);
        while (current != null) {
            left.remove(current);
            route.add(current);
            Place from = current;
            current = left.stream().min(Comparator.comparingDouble(p -> distance(from, p))).orElse(null);
        }
        return route;
    }

    /** Примерное расстояние: для сравнения «ближе/дальше» внутри страны этого достаточно. */
    private static double distance(Place a, Place b) {
        double dLat = a.getLat() - b.getLat();
        double dLng = (a.getLng() - b.getLng()) * Math.cos(Math.toRadians(a.getLat()));
        return dLat * dLat + dLng * dLng;
    }

    /** Область, где больше всего мест под интересы; при равенстве — где больше мест вообще. */
    private static List<Place> bestRegionPlaces(List<Place> all, List<String> interests) {
        Map<Region, List<Place>> byRegion = all.stream()
                .collect(Collectors.groupingBy(Place::getRegion, () -> new EnumMap<>(Region.class), Collectors.toList()));
        return byRegion.values().stream()
                .max(Comparator.comparingInt((List<Place> list) -> list.stream().mapToInt(p -> score(p, interests)).sum())
                        .thenComparingInt(List::size))
                .orElse(List.of());
    }

    /** Сколько интересов туриста подходят под тип места. */
    private static int score(Place p, List<String> interests) {
        return (int) interests.stream()
                .filter(i -> INTEREST_TYPES.getOrDefault(i, Set.of()).contains(p.getType()))
                .count();
    }

    // ---------- Мелочи ----------

    private static String titleFromPlaces(List<TripStopDto> stops) {
        return stops.stream().limit(2).map(s -> s.place().name()).collect(Collectors.joining(" · "));
    }

    private static String freeDayTitle(Lang lang) {
        return switch (lang) {
            case RU -> "Свободный день";
            case EN -> "Free day";
            case KY -> "Эркин күн";
        };
    }

    /** Пустая строка -> null, длинная обрезается. */
    private static String cut(String s, int max) {
        String t = s == null ? "" : s.strip();
        if (t.isEmpty()) {
            return null;
        }
        return t.length() > max ? t.substring(0, max) + "…" : t;
    }

    private static double round2(double v) {
        return Math.round(v * 100) / 100.0;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Не удалось собрать JSON для AI", e);
        }
    }
}
