package konok.kg.konok.service;

import konok.kg.konok.dto.TripParams;
import konok.kg.konok.entity.Region;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Запасной разбор запроса БЕЗ AI: регулярные выражения и словарь мест.
 * Работает, когда Gemini недоступен (нет ключа, лимит 429, таймаут), чтобы демо не падало.
 * Понимает русский и английский: «5 дней», «неделя», «$600», «600 долларов», «Каракол» → ISSYK_KUL,
 * и основные кыргызские слова: «5 күн», «ат минүү», «боз үй», «Ысык-Көл».
 */
@Component
public class FallbackParser {

    // UNICODE_CHARACTER_CLASS нужен, чтобы \b и \w работали с кириллицей
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS;

    /** «5 дней», «3 дня», «7-дневный», «4 days», «5 күн». (?<!\\d): из «100 дней» не вырезать «00 дней». */
    private static final Pattern DAYS = Pattern.compile("(?<!\\d)(\\d{1,3})\\s*-?\\s*(?:дн|день|сут|day|күн)", FLAGS);
    /** «выходные», «на выходных», «weekend» = 2 дня */
    private static final Pattern WEEKEND = Pattern.compile("выходн|weekend", FLAGS);
    /** «неделя», «2 недели», «a week», но не «weekend» */
    private static final Pattern WEEKS = Pattern.compile("(?:(\\d)\\s*)?(?:недел|week(?!end))", FLAGS);
    /** «$600», «$ 1 000», «$1,200» */
    private static final Pattern BUDGET_DOLLAR_FIRST = Pattern.compile("\\$\\s*(\\d+(?:[ ,]\\d{3})*)", FLAGS);
    /** «600$», «600 долларов», «600 usd», «600 dollars», «600 баксов» */
    private static final Pattern BUDGET_DOLLAR_AFTER = Pattern.compile("(\\d+(?:[ ,]\\d{3})*)\\s*(?:\\$|usd|долл|dollar|бакс)", FLAGS);
    /** Что идёт сразу после суммы, если она за день: «$80 в день», «80$/сутки», «50 долларов за день», «$60 a day», «$80 күнүнө». */
    private static final Pattern PER_DAY_AFTER = Pattern.compile("^\\w*\\s*(?:/|в|за|per|a|each)?\\s*(?:день|дня|сутк|сут|day|daily|night|ноч|күн)", FLAGS);
    /** Больше такой суммы бюджет не считаем (как и в разборе через AI). */
    private static final int MAX_BUDGET = 1_000_000;
    private static final int MAX_DAYS = 30;
    /** Слова, по которым понятно, что текст о поездке, даже если в нём нет ни сроков, ни мест. */
    private static final Pattern TRIP_WORDS = words("тур|поезд|путеше|отдох|отдых|гид|маршрут|экскурс|съезд|поехат|едем|"
            + "каникул|отпуск|кыргыз|киргиз|саякат|сапар|эс\\s*ал|trip|tour|travel|guide|vacation|holiday|visit|route|kyrgyz");

    /** Области и города/места в них. \b — начало слова, чтобы «ош» не находилось внутри «хорошо». */
    private static final Map<Region, Pattern> REGIONS = new LinkedHashMap<>();
    /** Интересы и слова, по которым их узнаём. */
    private static final Map<String, Pattern> INTERESTS = new LinkedHashMap<>();

    static {
        REGIONS.put(Region.ISSYK_KUL, words("иссык|issyk|ысык|каракол|karakol|чолпон|cholpon|джети|jeti|жети[- ]?өгүз|бостери|bosteri|барскаун|barskoon|сказк|skazka|тамга|tamga"));
        REGIONS.put(Region.NARYN, words("нарын|naryn|сон[- ]?кул|son[- ]?kul|song[- ]?kol|соң[- ]?көл|кочкор|kochkor|таш[- ]?рабат|tash[- ]?rabat"));
        REGIONS.put(Region.CHUY, words("бишкек|bishkek|чуй|чуйск|чүй|chui|chuy|ала[- ]?арч|ala[- ]?arch|бурана|burana|кегети|kegeti"));
        REGIONS.put(Region.TALAS, words("талас|talas"));
        REGIONS.put(Region.JALAL_ABAD, words("джалал|жалал|jalal|арсланбоб|арстанбап|arslanbob|сары[- ]?челек|sary[- ]?chelek"));
        REGIONS.put(Region.OSH, Pattern.compile("\\b(?:ош|оше|ошск\\w*|osh|сулайман|sulayman|узген|uzgen|алай|alay)\\b", FLAGS));
        REGIONS.put(Region.BATKEN, words("баткен|batken"));

        INTERESTS.put("horses", words("лошад|конн|кони|коня|конях|верхом|верхов|horse|riding|атчан|аттар|ат\\s+мин"));
        INTERESTS.put("yurts", words("юрт|yurt|боз\\s*үй"));
        INTERESTS.put("trekking", words("трек|поход|пеш|hik|trek|trail|жөө"));
        // «көл» и «тоо» после дефиса — часть названия («Ысык-Көл», «Сулайман-Тоо»), а не интерес
        INTERESTS.put("lakes", Pattern.compile("\\b(?:озер|озёр|lake)|(?<!-)\\bкөл", FLAGS));
        INTERESTS.put("mountains", Pattern.compile(
                "\\b(?:горы|горах|горам|горн|перевал|ледник|пик|mountain|glacier|peak)|(?<!-)\\bтоо", FLAGS));
        INTERESTS.put("culture", words("культур|традиц|кочев|ремесл|culture|tradition|nomad|маданият|салт|көчмөн"));
        INTERESTS.put("history", words("истор|древн|петроглиф|караван|шелков|history|histor|ancient|silk|тарых|байыркы"));
        INTERESTS.put("food", words("еда|кухн|бешбармак|плов|кумыс|food|cuisine|kumis|тамак|кымыз"));
        INTERESTS.put("photo", words("фото|снимк|photo|сүрөткө|сүрөт\\s+тарт"));
        INTERESTS.put("eagle_hunting", words("беркут|орл|соколин|охот|eagle|falcon|бүркүт|мүнүшкөр"));
        INTERESTS.put("jeep", words("джип|внедорож|jeep|4x4|off-?road"));
        INTERESTS.put("ski", words("лыж|сноуборд|ski|snowboard"));
    }

    /**
     * Полный результат разбора.
     * params.budget — бюджет на всю поездку, budgetPerDay — если сумма указана за день («$80 в день»).
     * regions — все названные области в порядке упоминания («Иссык-Куль и Нарын» -> [ISSYK_KUL, NARYN]).
     * looksLikeTrip = false: в тексте нет ничего о поездке («привет», «напиши стих»).
     */
    public record Details(TripParams params, Integer budgetPerDay, List<Region> regions, boolean looksLikeTrip) {
    }

    /** Разбирает текст. Не найденное остаётся null (interests — пустой список). */
    public TripParams parse(String text) {
        return parseDetailed(text).params();
    }

    public Details parseDetailed(String text) {
        String t = text == null ? "" : text;
        Integer[] budgets = parseBudgets(t);
        List<Region> regions = parseRegions(t);
        TripParams params = new TripParams(parseDays(t), budgets[0], regions.isEmpty() ? null : regions.get(0),
                parseInterests(t));
        boolean looksLikeTrip = params.days() != null || params.budget() != null || budgets[1] != null
                || params.region() != null || !params.interests().isEmpty() || TRIP_WORDS.matcher(t).find();
        return new Details(params, budgets[1], regions, looksLikeTrip);
    }

    private Integer parseDays(String t) {
        Matcher m = DAYS.matcher(t);
        if (m.find()) {
            return validDays(Integer.parseInt(m.group(1)));
        }
        if (WEEKEND.matcher(t).find()) {
            return 2;
        }
        Matcher w = WEEKS.matcher(t);
        if (w.find()) {
            int weeks = w.group(1) == null ? 1 : Integer.parseInt(w.group(1));
            return validDays(weeks * 7);
        }
        return null;
    }

    /**
     * Суммы в долларах: [0] — на всю поездку, [1] — за день. Берём первую сумму каждого вида.
     * «$600» — на всю поездку, «$80 в день» — за день.
     */
    private Integer[] parseBudgets(String t) {
        Integer total = null;
        Integer perDay = null;
        for (Pattern p : List.of(BUDGET_DOLLAR_FIRST, BUDGET_DOLLAR_AFTER)) {
            Matcher m = p.matcher(t);
            while (m.find()) {
                Integer amount = toAmount(m.group(1));
                if (amount == null) {
                    continue;
                }
                boolean daily = PER_DAY_AFTER.matcher(t.substring(m.end())).find();
                if (daily && perDay == null) {
                    perDay = amount;
                } else if (!daily && total == null) {
                    total = amount;
                }
            }
        }
        return new Integer[]{total, perDay};
    }

    /** «1 200» -> 1200. Слишком большие числа (их не уместить в int) и ноль — не бюджет. */
    private static Integer toAmount(String raw) {
        String digits = raw.replaceAll("\\D", "");
        if (digits.isEmpty() || digits.length() > 9) {
            return null;
        }
        int amount = Integer.parseInt(digits);
        return amount > 0 && amount <= MAX_BUDGET ? amount : null;
    }

    /** Если упомянуто несколько областей, берём ту, что раньше в тексте. */
    /** Все названные области, в том порядке, в каком они встречаются в тексте. */
    private List<Region> parseRegions(String t) {
        Map<Integer, Region> byPosition = new TreeMap<>();
        for (Map.Entry<Region, Pattern> e : REGIONS.entrySet()) {
            Matcher m = e.getValue().matcher(t);
            if (m.find()) {
                byPosition.put(m.start(), e.getKey());
            }
        }
        return List.copyOf(byPosition.values());
    }

    private List<String> parseInterests(String t) {
        List<String> result = new ArrayList<>();
        INTERESTS.forEach((code, pattern) -> {
            if (pattern.matcher(t).find()) {
                result.add(code);
            }
        });
        return result;
    }

    /** Больше 30 дней не бронируем: «45 дней» понимаем как 30. */
    private static Integer validDays(int days) {
        return days >= 1 ? Math.min(days, MAX_DAYS) : null;
    }

    /** Список начал слов через | -> шаблон «слово начинается с одного из них». */
    private static Pattern words(String stems) {
        return Pattern.compile("\\b(?:" + stems + ")", FLAGS);
    }
}
