package konok.kg.konok.service;

/** Подсказки туристу, когда показать нечего. На языке lang из запроса: ru, en или ky. */
final class TripMessages {

    private TripMessages() {
    }

    static String noGuides(Lang lang) {
        return switch (lang) {
            case RU -> "Нет гидов в бюджете. Попробуйте увеличить бюджет или убрать регион.";
            case EN -> "No guides fit this budget. Try a bigger budget or remove the region.";
            case KY -> "Бул бюджетке туура келген гид жок. Бюджетти көбөйтүп же аймакты алып салып көрүңүз.";
        };
    }

    /** Для подбора гида (/api/match). */
    static String offTopicMatch(TripTopic topic, Lang lang) {
        if (topic == TripTopic.OTHER_COUNTRY) {
            return switch (lang) {
                case RU -> "Konok подбирает гидов только по Кыргызстану. "
                           + "Попробуйте, например: «5 дней, лошади, юрты, $600, Нарын».";
                case EN -> "Konok only covers Kyrgyzstan. Try, for example: “5 days, horses, yurts, $600, Naryn”.";
                case KY -> "Konok гиддерди Кыргызстан боюнча гана тандайт. "
                           + "Мисалы, минтип жазып көрүңүз: «5 күн, ат минүү, боз үй, $600, Нарын».";
            };
        }
        return switch (lang) {
            case RU -> "Я подбираю местных гидов по Кыргызстану. Опишите поездку: сколько дней, бюджет, "
                       + "что хотите увидеть. Например: «5 дней, лошади, юрты, $600, Нарын».";
            case EN -> "I match travellers with local guides in Kyrgyzstan. Describe your trip: how many days, budget, "
                       + "what you want to see. For example: “5 days, horses, yurts, $600, Naryn”.";
            case KY -> "Мен Кыргызстан боюнча жергиликтүү гиддерди тандап берем. Сапарыңызды сүрөттөп бериңиз: "
                       + "канча күн, бюджет, эмнени көргүңүз келет. Мисалы: «5 күн, ат минүү, боз үй, $600, Нарын».";
        };
    }

    /** Для маршрута «Самостоятельно» (/api/self-trip). */
    static String offTopicRoute(TripTopic topic, Lang lang) {
        if (topic == TripTopic.OTHER_COUNTRY) {
            return switch (lang) {
                case RU -> "Konok строит маршруты только по Кыргызстану. "
                           + "Попробуйте, например: «3 дня на Иссык-Куле, каньоны и озеро».";
                case EN -> "Konok only covers Kyrgyzstan. Try, for example: “3 days at Issyk-Kul, canyons and the lake”.";
                case KY -> "Konok маршруттарды Кыргызстан боюнча гана түзөт. "
                           + "Мисалы, минтип жазып көрүңүз: «Ысык-Көлдө 3 күн, каньондор жана көл».";
            };
        }
        return switch (lang) {
            case RU -> "Я строю маршруты по Кыргызстану. Опишите поездку: сколько дней, куда и что хотите увидеть. "
                       + "Например: «3 дня на Иссык-Куле, каньоны и озеро».";
            case EN -> "I build trip routes around Kyrgyzstan. Describe your trip: how many days, where and what you want "
                       + "to see. For example: “3 days at Issyk-Kul, canyons and the lake”.";
            case KY -> "Мен Кыргызстан боюнча маршрут түзөм. Сапарыңызды сүрөттөп бериңиз: канча күн, кайда жана "
                       + "эмнени көргүңүз келет. Мисалы: «Ысык-Көлдө 3 күн, каньондор жана көл».";
        };
    }
}
