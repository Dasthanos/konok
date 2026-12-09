package konok.kg.konok.service;

import konok.kg.konok.dto.TripParams;
import konok.kg.konok.entity.Region;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Запасной разбор запроса БЕЗ AI: регулярные выражения и словарь мест.
 * Работает, когда Gemini недоступен (нет ключа, лимит 429, таймаут), чтобы демо не падало.
 * Понимает русский и английский: «5 дней», «неделя», «$600», «600 долларов», «Каракол» → ISSYK_KUL.
 */
@Component
public class FallbackParser {

    // UNICODE_CHARACTER_CLASS нужен, чтобы \b и \w работали с кириллицей
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS;

    /** «5 дней», «3 дня», «7-дневный», «4 days» */
    private static final Pattern DAYS = Pattern.compile("(\\d{1,2})\\s*-?\\s*(?:дн|день|сут|day)", FLAGS);
    /** «выходные», «на выходных», «weekend» = 2 дня */
    private static final Pattern WEEKEND = Pattern.compile("выходн|weekend", FLAGS);
    /** «неделя», «2 недели», «a week», но не «weekend» */
    private static final Pattern WEEKS = Pattern.compile("(?:(\\d)\\s*)?(?:недел|week(?!end))", FLAGS);
    /** «$600», «$ 1 000», «$1,200» */
    private static final Pattern BUDGET_DOLLAR_FIRST = Pattern.compile("\\$\\s*(\\d+(?:[ ,]\\d{3})*)", FLAGS);
    /** «600$», «600 долларов», «600 usd», «600 dollars», «600 баксов» */
    private static final Pattern BUDGET_DOLLAR_AFTER = Pattern.compile("(\\d+(?:[ ,]\\d{3})*)\\s*(?:\\$|usd|долл|dollar|бакс)", FLAGS);

    /** Области и города/места в них. \b — начало слова, чтобы «ош» не находилось внутри «хорошо». */
    private static final Map<Region, Pattern> REGIONS = new LinkedHashMap<>();
    /** Интересы и слова, по которым их узнаём. */
    private static final Map<String, Pattern> INTERESTS = new LinkedHashMap<>();

    static {
        REGIONS.put(Region.ISSYK_KUL, words("иссык|issyk|ысык|каракол|karakol|чолпон|cholpon|джети|jeti|бостери|bosteri|барскаун|barskoon|сказк|skazka|тамга|tamga"));
        REGIONS.put(Region.NARYN, words("нарын|naryn|сон[- ]?кул|son[- ]?kul|song[- ]?kol|кочкор|kochkor|таш[- ]?рабат|tash[- ]?rabat"));
        REGIONS.put(Region.CHUY, words("бишкек|bishkek|чуй|чуйск|chui|chuy|ала[- ]?арч|ala[- ]?arch|бурана|burana|кегети|kegeti"));
        REGIONS.put(Region.TALAS, words("талас|talas"));
        REGIONS.put(Region.JALAL_ABAD, words("джалал|жалал|jalal|арсланбоб|arslanbob|сары[- ]?челек|sary[- ]?chelek"));
        REGIONS.put(Region.OSH, Pattern.compile("\\b(?:ош|оше|ошск\\w*|osh|сулайман|sulayman|узген|uzgen|алай|alay)\\b", FLAGS));
        REGIONS.put(Region.BATKEN, words("баткен|batken"));

        INTERESTS.put("horses", words("лошад|конн|кони|коня|конях|верхом|верхов|horse|riding"));
        INTERESTS.put("yurts", words("юрт|yurt"));
        INTERESTS.put("trekking", words("трек|поход|пеш|hik|trek|trail"));
        INTERESTS.put("lakes", words("озер|озёр|lake"));
        INTERESTS.put("mountains", words("горы|горах|горам|горн|перевал|ледник|пик|mountain|glacier|peak"));
        INTERESTS.put("culture", words("культур|традиц|кочев|ремесл|culture|tradition|nomad"));
        INTERESTS.put("history", words("истор|древн|петроглиф|караван|шелков|history|histor|ancient|silk"));
        INTERESTS.put("food", words("еда|кухн|бешбармак|плов|кумыс|food|cuisine|kumis"));
        INTERESTS.put("photo", words("фото|снимк|photo"));
        INTERESTS.put("eagle_hunting", words("беркут|орл|соколин|охот|eagle|falcon"));
        INTERESTS.put("jeep", words("джип|внедорож|jeep|4x4|off-?road"));
        INTERESTS.put("ski", words("лыж|сноуборд|ski|snowboard"));
    }

    /** Разбирает текст. Не найденное остаётся null (interests — пустой список). */
    public TripParams parse(String text) {
        String t = text == null ? "" : text;
        return new TripParams(parseDays(t), parseBudget(t), parseRegion(t), parseInterests(t));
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

    private Integer parseBudget(String t) {
        for (Pattern p : List.of(BUDGET_DOLLAR_FIRST, BUDGET_DOLLAR_AFTER)) {
            Matcher m = p.matcher(t);
            if (m.find()) {
                int amount = Integer.parseInt(m.group(1).replaceAll("\\D", ""));
                return amount > 0 ? amount : null;
            }
        }
        return null;
    }

    /** Если упомянуто несколько областей, берём ту, что раньше в тексте. */
    private Region parseRegion(String t) {
        Region best = null;
        int bestPos = Integer.MAX_VALUE;
        for (Map.Entry<Region, Pattern> e : REGIONS.entrySet()) {
            Matcher m = e.getValue().matcher(t);
            if (m.find() && m.start() < bestPos) {
                best = e.getKey();
                bestPos = m.start();
            }
        }
        return best;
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

    private static Integer validDays(int days) {
        return days >= 1 && days <= 30 ? days : null;
    }

    /** Список начал слов через | -> шаблон «слово начинается с одного из них». */
    private static Pattern words(String stems) {
        return Pattern.compile("\\b(?:" + stems + ")", FLAGS);
    }
}
