package konok.kg.konok.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Коды интересов (они же специализации гидов) и их названия для текстов-объяснений: по-русски, по-английски и по-кыргызски. */
public final class Interests {

    public static final Map<String, String> LABELS;

    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("horses", "конные туры");
        m.put("yurts", "юрты");
        m.put("trekking", "треккинг");
        m.put("lakes", "озёра");
        m.put("mountains", "горы");
        m.put("culture", "культура");
        m.put("history", "история");
        m.put("food", "кухня");
        m.put("photo", "фото");
        m.put("eagle_hunting", "беркутчи");
        m.put("jeep", "джип-туры");
        m.put("ski", "лыжи");
        LABELS = Collections.unmodifiableMap(m);
    }

    private static final Map<String, String> LABELS_EN = Map.ofEntries(
            Map.entry("horses", "horse riding"), Map.entry("yurts", "yurts"), Map.entry("trekking", "trekking"),
            Map.entry("lakes", "lakes"), Map.entry("mountains", "mountains"), Map.entry("culture", "culture"),
            Map.entry("history", "history"), Map.entry("food", "local food"), Map.entry("photo", "photography"),
            Map.entry("eagle_hunting", "eagle hunting"), Map.entry("jeep", "jeep tours"), Map.entry("ski", "skiing"));

    private static final Map<String, String> LABELS_KY = Map.ofEntries(
            Map.entry("horses", "атчан турлар"), Map.entry("yurts", "боз үйлөр"), Map.entry("trekking", "треккинг"),
            Map.entry("lakes", "көлдөр"), Map.entry("mountains", "тоолор"), Map.entry("culture", "маданият"),
            Map.entry("history", "тарых"), Map.entry("food", "улуттук тамак-аш"), Map.entry("photo", "сүрөткө тартуу"),
            Map.entry("eagle_hunting", "бүркүтчүлүк"), Map.entry("jeep", "джип-турлар"), Map.entry("ski", "лыжа тебүү"));

    private Interests() {
    }

    /** Оставляет только известные коды, без повторов. */
    public static List<String> clean(Iterable<String> codes) {
        List<String> result = new ArrayList<>();
        for (String code : codes) {
            String c = code == null ? "" : code.trim().toLowerCase();
            if (LABELS.containsKey(c) && !result.contains(c)) {
                result.add(c);
            }
        }
        return result;
    }

    /** ["horses", "yurts"] -> "конные туры, юрты" */
    public static String labels(List<String> codes) {
        return labels(codes, Lang.RU);
    }

    /** ["horses", "yurts"] + EN -> "horse riding, yurts" */
    public static String labels(List<String> codes, Lang lang) {
        Map<String, String> names = switch (lang) {
            case RU -> LABELS;
            case EN -> LABELS_EN;
            case KY -> LABELS_KY;
        };
        return codes.stream().map(c -> names.getOrDefault(c, c)).collect(Collectors.joining(", "));
    }
}
