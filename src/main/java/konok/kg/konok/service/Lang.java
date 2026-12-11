package konok.kg.konok.service;

import java.util.Locale;

/**
 * На каком языке писать тексты для туриста: объяснения и советы AI, подсказки, названия свободных дней.
 *
 * Фронт присылает поле lang — язык сайта: "ru", "en" или "ky". Если поля нет или значение незнакомое,
 * язык определяем по тексту запроса, как раньше: есть кириллица — русский, нет — английский.
 */
public enum Lang {
    RU, EN, KY;

    public static Lang of(String code, String text) {
        // Регистр и пробелы не важны, «en-US» читаем как «en»
        String c = code == null ? "" : code.strip().toLowerCase(Locale.ROOT).split("[-_]", 2)[0];
        return switch (c) {
            case "ru" -> RU;
            case "en" -> EN;
            case "ky" -> KY;
            default -> hasCyrillic(text) ? RU : EN; // поля нет или код незнакомый: смотрим на текст
        };
    }

    private static boolean hasCyrillic(String text) {
        return text != null && text.codePoints()
                .anyMatch(cp -> Character.UnicodeBlock.of(cp) == Character.UnicodeBlock.CYRILLIC);
    }
}
