package konok.kg.konok.service;

import com.fasterxml.jackson.databind.JsonNode;
import konok.kg.konok.dto.TripParams;
import konok.kg.konok.entity.Region;
import konok.kg.konok.exception.AiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Разбор текста туриста в параметры поездки (дни, бюджет, область, интересы).
 * Общий для /api/match и /api/self-trip: сначала AI, если он недоступен — регулярки (FallbackParser).
 *
 * Первым делом решаем, о поездке ли текст вообще (topic). На «привет» или «напиши стих»
 * сервисы не подбирают гидов и места, а отвечают подсказкой, как описать поездку.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TripParamsParser {

    /** Больше 30 дней не бронируем: «40 дней» понимаем как 30. */
    static final int MAX_DAYS = 30;
    private static final int MAX_BUDGET = 1_000_000;

    /**
     * Результат разбора.
     * regions — все области, которые назвал турист (пусто — по всей стране). Если область одна,
     * она же в params.region; если несколько («Иссык-Куль и Нарын»), params.region = null.
     * topic != TRIP: текст не о поездке по Кыргызстану, все поля params пустые (null).
     * aiWorked = false: AI не ответил, поэтому следующий вызов AI в этом запросе тоже не делаем,
     * чтобы не ждать ещё один таймаут.
     */
    public record Result(TripParams params, List<Region> regions, TripTopic topic, boolean aiWorked) {
        public boolean isTrip() {
            return topic == TripTopic.TRIP;
        }
    }

    /** Что понял AI или запасной разбор, до подстановки значений по умолчанию. */
    private record Raw(TripTopic topic, Integer days, Integer budget, Integer budgetPerDay, List<Region> regions,
                       List<String> interests) {
    }

    private static final String PARSE_PROMPT = """
            Ты разбираешь запрос туриста для сервиса Konok. Konok подбирает местных гидов и строит маршруты
            ТОЛЬКО по Кыргызстану. Верни JSON строго по схеме.

            topic — о чём текст. Реши это первым.
              TRIP — турист хочет поехать, отдохнуть, найти гида, тур или маршрут в Кыргызстане, или страна не названа.
                Сюда же короткие запросы вроде «Нарын», «лошади и юрты», «5 дней, $300», «хочу в горы»,
                «что посмотреть?». Если среди мест поездки есть Кыргызстан или его места — это TRIP.
              OTHER_COUNTRY — турист хочет поехать в другую страну или город за пределами Кыргызстана
                (Париж, Турция, Дубай, Алматы, Москва и т. п.) и не упоминает Кыргызстан.
              NOT_TRIP — текст не о путешествиях: приветствие, болтовня, вопросы на другие темы,
                просьбы написать стих, код или эссе, бессмысленный набор букв.
            Если topic не TRIP: days, budget и budgetPerDay — null, regions и interests — пустые списки.

            days — сколько дней длится поездка. «неделя» = 7, «выходные» = 2. Если срок не указан, null.
              Если указано больше 30 дней, всё равно пиши число из текста.
            budget — общий бюджет на всю поездку в долларах США, целое число. Ставь ТОЛЬКО если в тексте есть
              конкретная сумма на всю поездку.
            budgetPerDay — бюджет на один день в долларах, если сумма указана за день или сутки
              («$80 в день», «50 долларов/сутки», «$60 a day»). Тогда budget — null, если общей суммы в тексте нет.
            Сумму в сомах, рублях, тенге или евро переведи в доллары по примерному курсу и округли.
            Слова «дёшево», «недорого», «эконом», «cheap», «budget trip» — это НЕ сумма: budget и budgetPerDay — null.
            Никогда не придумывай сумму.
            regions — области Кыргызстана, куда хочет турист, коды из списка. Пиши ТОЛЬКО области, которые прямо названы
              в тексте: сама область, город или место в ней. Названо несколько — пиши все («Иссык-Куль и Нарын»).
              Не названо ни одного места — пустой список. Общие слова «горы», «озеро», «природа», «палатки»
              без названия места — это НЕ область. «Вся страна», «весь Кыргызстан» — тоже пустой список. Не угадывай.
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
              Занятия, которых нет в списке (дайвинг, сёрфинг, шопинг), в interests не пиши.
            Ничего не придумывай: чего нет в тексте, того нет в ответе.
            """;

    private static final String PARSE_SCHEMA = """
            {
              "type": "object",
              "properties": {
                "topic":        {"type": "string", "enum": ["TRIP", "OTHER_COUNTRY", "NOT_TRIP"]},
                "days":         {"type": ["integer", "null"], "minimum": 1},
                "budget":       {"type": ["integer", "null"], "minimum": 1},
                "budgetPerDay": {"type": ["integer", "null"], "minimum": 1},
                "regions": {"type": "array",
                            "items": {"type": "string",
                                      "enum": ["CHUY", "ISSYK_KUL", "NARYN", "TALAS", "JALAL_ABAD", "OSH", "BATKEN"]}},
                "interests": {"type": "array",
                              "items": {"type": "string",
                                        "enum": ["horses", "yurts", "trekking", "lakes", "mountains", "culture",
                                                 "history", "food", "photo", "eagle_hunting", "jeep", "ski"]}}
              },
              "required": ["topic", "days", "budget", "budgetPerDay", "regions", "interests"]
            }
            """;

    private final GeminiClient gemini;
    private final FallbackParser fallbackParser;

    /** @param defaultDays сколько дней брать, если в тексте срок не указан */
    public Result parse(String text, int defaultDays) {
        Raw raw = null;
        boolean aiWorked = false;
        if (gemini.isEnabled()) {
            try {
                raw = parseWithAi(text);
                aiWorked = true;
            } catch (AiException e) {
                log.warn("AI-разбор не удался ({}), дальше без AI", e.getMessage());
            }
        }
        if (raw == null) {
            raw = parseWithoutAi(text);
        }

        if (raw.topic() != TripTopic.TRIP) {
            log.info("Запрос не о поездке по Кыргызстану: {}", raw.topic());
            return new Result(new TripParams(null, null, null, List.of()), List.of(), raw.topic(), aiWorked);
        }
        int days = raw.days() != null ? raw.days() : defaultDays;
        Region region = raw.regions().size() == 1 ? raw.regions().get(0) : null;
        TripParams params = new TripParams(days, totalBudget(raw.budget(), raw.budgetPerDay(), days),
                region, raw.interests());
        return new Result(params, raw.regions(), TripTopic.TRIP, aiWorked);
    }

    /** «$80 в день» на 5 дней — это $400. Если указаны обе суммы, берём ту, что строже. */
    private static Integer totalBudget(Integer total, Integer perDay, int days) {
        if (perDay == null) {
            return total;
        }
        int fromPerDay = (int) Math.min((long) perDay * days, MAX_BUDGET);
        return total == null ? fromPerDay : Math.min(total, fromPerDay);
    }

    private Raw parseWithAi(String text) {
        JsonNode json = gemini.generateJson(PARSE_PROMPT, text, PARSE_SCHEMA);

        // Модели доверяем, но проверяем: всё, что вне допустимых значений, считаем «не указано»
        Integer days = intOrNull(json.path("days"));
        if (days != null) {
            days = days >= 1 ? Math.min(days, MAX_DAYS) : null;
        }
        Integer budget = inRange(intOrNull(json.path("budget")));
        Integer budgetPerDay = inRange(intOrNull(json.path("budgetPerDay")));
        List<String> interests = new ArrayList<>();
        json.path("interests").forEach(node -> interests.add(node.asText()));

        return new Raw(parseTopic(json.path("topic")), days, budget, budgetPerDay, parseRegions(json.path("regions")),
                Interests.clean(interests));
    }

    /** Без AI: регулярки. Не нашли ничего о поездке («привет») — значит, текст не о ней. */
    private Raw parseWithoutAi(String text) {
        FallbackParser.Details d = fallbackParser.parseDetailed(text);
        TripParams p = d.params();
        TripTopic topic = d.looksLikeTrip() ? TripTopic.TRIP : TripTopic.NOT_TRIP;
        return new Raw(topic, p.days(), p.budget(), d.budgetPerDay(), d.regions(), p.interests());
    }

    /** Целое число из ответа или null. canConvertToInt защищает от переполнения на огромных числах. */
    private static Integer intOrNull(JsonNode node) {
        return node.isNumber() && node.canConvertToInt() ? node.asInt() : null;
    }

    private static Integer inRange(Integer budget) {
        return budget != null && budget >= 1 && budget <= MAX_BUDGET ? budget : null;
    }

    /** Если модель не вернула topic (не должно быть), считаем, что это поездка, как раньше. */
    private static TripTopic parseTopic(JsonNode node) {
        try {
            return node.isTextual() ? TripTopic.valueOf(node.asText()) : TripTopic.TRIP;
        } catch (IllegalArgumentException e) {
            return TripTopic.TRIP;
        }
    }

    /** Коды областей из ответа; неизвестные и повторы пропускаем. */
    private static List<Region> parseRegions(JsonNode node) {
        Set<Region> regions = new LinkedHashSet<>();
        for (JsonNode item : node) {
            try {
                regions.add(Region.valueOf(item.asText()));
            } catch (IllegalArgumentException ignored) {
                // модель вернула что-то не из списка: просто пропускаем
            }
        }
        return List.copyOf(regions);
    }
}
