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
}
