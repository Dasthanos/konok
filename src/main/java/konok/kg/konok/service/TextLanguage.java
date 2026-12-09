package konok.kg.konok.service;

/** На каком языке отвечать туристу: есть кириллица — по-русски, нет — по-английски. */
public final class TextLanguage {

    private TextLanguage() {
    }

    public static boolean isRussian(String text) {
        return text != null && text.codePoints()
                .anyMatch(cp -> Character.UnicodeBlock.of(cp) == Character.UnicodeBlock.CYRILLIC);
    }
}
