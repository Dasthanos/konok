package konok.kg.konok.service;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * На каком языке писать тексты для туриста: объяснения и советы AI, подсказки, названия свободных дней.
 *
 * Фронт присылает поле lang — язык сайта: "ru", "en" или "ky". Если поля нет или значение незнакомое,
 * язык определяем по самому тексту запроса (см. detect).
 */
public enum Lang {
    RU, EN, KY;

    /** Буквы, которые есть в кыргызском алфавите и которых нет в русском. */
    private static final Pattern KYRGYZ_LETTERS = Pattern.compile("[ңөүҢӨҮ]");
    private static final Pattern NOT_LETTERS = Pattern.compile("[^\\p{L}]+");

    public static Lang of(String code, String text) {
        // Регистр и пробелы не важны, «en-US» читаем как «en»
        String c = code == null ? "" : code.strip().toLowerCase(Locale.ROOT).split("[-_]", 2)[0];
        return switch (c) {
            case "ru" -> RU;
            case "en" -> EN;
            case "ky" -> KY;
            default -> detect(text); // поля нет или код незнакомый: смотрим на текст
        };
    }

    /**
     * Язык по тексту. Нет кириллицы — английский. Кириллица — кыргызский, если буквы ң, ө, ү есть
     * хотя бы в каждом третьем слове («5 күн, ат минүү, боз үйлөр»), иначе русский.
     * Слова с большой буквы не считаем: «Ысык-Көл» или «Соң-Көл» в русском тексте — это названия мест.
     */
    static Lang detect(String text) {
        if (text == null || !hasCyrillic(text)) {
            return EN;
        }
        int words = 0;
        int kyrgyzWords = 0;
        for (String word : NOT_LETTERS.split(text)) {
            if (word.isEmpty() || !Character.isLowerCase(word.codePointAt(0)) || !hasCyrillic(word)) {
                continue;
            }
            words++;
            if (KYRGYZ_LETTERS.matcher(word).find()) {
                kyrgyzWords++;
            }
        }
        return words > 0 && kyrgyzWords * 3 >= words ? KY : RU;
    }

    private static boolean hasCyrillic(String text) {
        return text.codePoints().anyMatch(cp -> Character.UnicodeBlock.of(cp) == Character.UnicodeBlock.CYRILLIC);
    }
}
