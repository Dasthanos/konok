package konok.kg.konok.service;

/**
 * Подсказки туристу, когда показать нечего. Язык — как у запроса:
 * есть кириллица — по-русски, нет — по-английски.
 */
final class TripMessages {

    private TripMessages() {
    }

    static String noGuides(String text) {
        return TextLanguage.isRussian(text)
                ? "Нет гидов в бюджете. Попробуйте увеличить бюджет или убрать регион."
                : "No guides fit this budget. Try a bigger budget or remove the region.";
    }

    /** Для подбора гида (/api/match). */
    static String offTopicMatch(TripTopic topic, String text) {
        boolean ru = TextLanguage.isRussian(text);
        if (topic == TripTopic.OTHER_COUNTRY) {
            return ru
                    ? "Konok подбирает гидов только по Кыргызстану. Попробуйте, например: «5 дней, лошади, юрты, $600, Нарын»."
                    : "Konok only covers Kyrgyzstan. Try, for example: “5 days, horses, yurts, $600, Naryn”.";
        }
        return ru
                ? "Я подбираю местных гидов по Кыргызстану. Опишите поездку: сколько дней, бюджет, что хотите увидеть. "
                  + "Например: «5 дней, лошади, юрты, $600, Нарын»."
                : "I match travellers with local guides in Kyrgyzstan. Describe your trip: how many days, budget, "
                  + "what you want to see. For example: “5 days, horses, yurts, $600, Naryn”.";
    }

    /** Для маршрута «Самостоятельно» (/api/self-trip). */
    static String offTopicRoute(TripTopic topic, String text) {
        boolean ru = TextLanguage.isRussian(text);
        if (topic == TripTopic.OTHER_COUNTRY) {
            return ru
                    ? "Konok строит маршруты только по Кыргызстану. Попробуйте, например: «3 дня на Иссык-Куле, каньоны и озеро»."
                    : "Konok only covers Kyrgyzstan. Try, for example: “3 days at Issyk-Kul, canyons and the lake”.";
        }
        return ru
                ? "Я строю маршруты по Кыргызстану. Опишите поездку: сколько дней, куда и что хотите увидеть. "
                  + "Например: «3 дня на Иссык-Куле, каньоны и озеро»."
                : "I build trip routes around Kyrgyzstan. Describe your trip: how many days, where and what you want "
                  + "to see. For example: “3 days at Issyk-Kul, canyons and the lake”.";
    }
}
