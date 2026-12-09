package konok.kg.konok.service;

import com.fasterxml.jackson.databind.JsonNode;
import konok.kg.konok.dto.TripParams;
import konok.kg.konok.entity.Region;
import konok.kg.konok.exception.AiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Разбор текста туриста в параметры поездки (дни, бюджет, область, интересы).
 * Общий для /api/match и /api/self-trip: сначала AI, если он недоступен — регулярки (FallbackParser).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TripParamsParser {

    /**
     * Результат разбора.
     * aiWorked = false: AI не ответил, поэтому следующий вызов AI в этом запросе тоже не делаем,
     * чтобы не ждать ещё один таймаут.
     */
    public record Result(TripParams params, boolean aiWorked) {
    }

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

    private final GeminiClient gemini;
    private final FallbackParser fallbackParser;

    /** @param defaultDays сколько дней брать, если в тексте срок не указан */
    public Result parse(String text, int defaultDays) {
        TripParams params = null;
        boolean aiWorked = false;
        if (gemini.isEnabled()) {
            try {
                params = parseWithAi(text);
                aiWorked = true;
            } catch (AiException e) {
                log.warn("AI-разбор не удался ({}), дальше без AI", e.getMessage());
            }
        }
        if (params == null) {
            params = fallbackParser.parse(text);
        }
        if (params.days() == null) {
            params = params.withDays(defaultDays);
        }
        return new Result(params, aiWorked);
    }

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
}
