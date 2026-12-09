package konok.kg.konok.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Коды интересов (они же специализации гидов) и их русские названия для текстов-объяснений. */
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
        return codes.stream().map(c -> LABELS.getOrDefault(c, c)).collect(Collectors.joining(", "));
    }
}
