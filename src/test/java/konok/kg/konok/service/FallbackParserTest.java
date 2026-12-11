package konok.kg.konok.service;

import konok.kg.konok.dto.TripParams;
import konok.kg.konok.entity.Region;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FallbackParserTest {

    private final FallbackParser parser = new FallbackParser();

    @Test
    void parsesDemoRequest() {
        TripParams p = parser.parse("5 дней, лошади, юрты, $600, Нарын");

        assertThat(p.days()).isEqualTo(5);
        assertThat(p.budget()).isEqualTo(600);
        assertThat(p.region()).isEqualTo(Region.NARYN);
        assertThat(p.interests()).containsExactly("horses", "yurts");
    }

    @Test
    void understandsCitiesWeeksAndDollarWords() {
        TripParams p = parser.parse("Неделя в Караколе, горы и озёра, бюджет 1 200 долларов");

        assertThat(p.days()).isEqualTo(7);
        assertThat(p.budget()).isEqualTo(1200);
        assertThat(p.region()).isEqualTo(Region.ISSYK_KUL);
        assertThat(p.interests()).containsExactly("lakes", "mountains");
    }

    @Test
    void englishRequest() {
        TripParams p = parser.parse("3 days near Bishkek, hiking and food, 250$");

        assertThat(p.days()).isEqualTo(3);
        assertThat(p.budget()).isEqualTo(250);
        assertThat(p.region()).isEqualTo(Region.CHUY);
        assertThat(p.interests()).containsExactly("trekking", "food");
    }

    @Test
    void missingValuesStayNullAndWordOshIsNotFoundInsideOtherWords() {
        TripParams p = parser.parse("Хочу хорошо отдохнуть недорого");

        assertThat(p.days()).isNull();
        assertThat(p.budget()).isNull();
        assertThat(p.region()).isNull();
        assertThat(p.interests()).isEmpty();
    }

    @Test
    void weekendIsTwoDaysNotAWeek() {
        assertThat(parser.parse("Weekend near Bishkek, history").days()).isEqualTo(2);
        assertThat(parser.parse("На выходные в горы").days()).isEqualTo(2);
        assertThat(parser.parse("2 weeks in Naryn").days()).isEqualTo(14);
    }

    @Test
    void oshAsAWord() {
        assertThat(parser.parse("2 дня в Оше").region()).isEqualTo(Region.OSH);
    }

    @Test
    void budgetPerDayIsSeparatedFromTotal() {
        FallbackParser.Details perDay = parser.parseDetailed("5 дней в Нарыне, до $80 в день");
        assertThat(perDay.params().budget()).isNull();
        assertThat(perDay.budgetPerDay()).isEqualTo(80);

        assertThat(parser.parseDetailed("50 долларов за день").budgetPerDay()).isEqualTo(50);
        assertThat(parser.parseDetailed("$60 a day, Karakol").budgetPerDay()).isEqualTo(60);
        assertThat(parser.parseDetailed("80$/сутки").budgetPerDay()).isEqualTo(80);

        FallbackParser.Details total = parser.parseDetailed("$600 на 5 дней");
        assertThat(total.params().budget()).isEqualTo(600);
        assertThat(total.budgetPerDay()).isNull();
        assertThat(parser.parseDetailed("$300 за 3 дня").params().budget()).isEqualTo(300);
    }

    @Test
    void longTripsAreCappedAt30Days() {
        assertThat(parser.parse("40 дней в Караколе").days()).isEqualTo(30);
        assertThat(parser.parse("100 дней в горах").days()).isEqualTo(30);
    }

    @Test
    void hugeAmountIsNotABudgetAndDoesNotCrash() {
        assertThat(parser.parse("3 дня, бюджет $99999999999").budget()).isNull();
    }

    @Test
    void findsAllNamedRegionsInOrder() {
        FallbackParser.Details d = parser.parseDetailed("Неделя: Каракол, потом Сон-Куль");

        assertThat(d.regions()).containsExactly(Region.ISSYK_KUL, Region.NARYN);
        assertThat(d.params().region()).isEqualTo(Region.ISSYK_KUL);
    }

    @Test
    void recognizesTextsThatAreNotAboutTrips() {
        assertThat(parser.parseDetailed("привет").looksLikeTrip()).isFalse();
        assertThat(parser.parseDetailed("напиши стих про кота").looksLikeTrip()).isFalse();
        assertThat(parser.parseDetailed("как дела?").looksLikeTrip()).isFalse();

        assertThat(parser.parseDetailed("хочу отдохнуть").looksLikeTrip()).isTrue();
        assertThat(parser.parseDetailed("Hello! I want to visit Kyrgyzstan").looksLikeTrip()).isTrue();
        assertThat(parser.parseDetailed("Нарын").looksLikeTrip()).isTrue();
    }

    @Test
    void understandsKyrgyzExamplesFromTheSite() {
        TripParams p = parser.parse("5 күн, ат минүү, боз үйлөр, $600, Нарын");

        assertThat(p.days()).isEqualTo(5);
        assertThat(p.budget()).isEqualTo(600);
        assertThat(p.region()).isEqualTo(Region.NARYN);
        assertThat(p.interests()).containsExactly("horses", "yurts");

        TripParams lake = parser.parse("Ысык-Көлдө 3 күн, каньондор жана көл");
        assertThat(lake.days()).isEqualTo(3);
        assertThat(lake.region()).isEqualTo(Region.ISSYK_KUL);
        assertThat(lake.interests()).containsExactly("lakes");
    }

    @Test
    void kyrgyzPlaceNamesAreRegionsNotInterests() {
        assertThat(parser.parse("Ысык-Көлгө 5 күн, ат минүү").interests()).containsExactly("horses");
        assertThat(parser.parse("Соң-Көл, 3 күн").region()).isEqualTo(Region.NARYN);
        assertThat(parser.parse("Сулайман-Тоо").interests()).isEmpty();
    }

    @Test
    void kyrgyzBudgetPerDay() {
        FallbackParser.Details d = parser.parseDetailed("Нарын, $80 күнүнө");

        assertThat(d.budgetPerDay()).isEqualTo(80);
        assertThat(d.params().budget()).isNull();
    }
}
