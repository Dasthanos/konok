package konok.kg.konok.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import konok.kg.konok.dto.TripParams;
import konok.kg.konok.entity.Region;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

/** Разбор без AI (ключ пустой): проверяем то, что TripParamsParser делает сам, поверх FallbackParser. */
class TripParamsParserTest {

    private final TripParamsParser parser = new TripParamsParser(
            new GeminiClient(RestClient.builder(), new ObjectMapper(), "", "test-model"),
            new FallbackParser());

    @Test
    void budgetPerDayBecomesTotalBudget() {
        TripParamsParser.Result r = parser.parse("5 дней в Нарыне, до $80 в день", 3);

        assertThat(r.isTrip()).isTrue();
        assertThat(r.aiWorked()).isFalse();
        assertThat(r.params().days()).isEqualTo(5);
        assertThat(r.params().budget()).isEqualTo(400);
        assertThat(r.params().region()).isEqualTo(Region.NARYN);
    }

    @Test
    void budgetPerDayUsesDefaultDaysWhenNoDuration() {
        TripParams p = parser.parse("Иссык-Куль, $50 в день", 3).params();

        assertThat(p.days()).isEqualTo(3);
        assertThat(p.budget()).isEqualTo(150);
    }

    @Test
    void severalRegionsLeaveRegionEmptyButKeepTheList() {
        TripParamsParser.Result r = parser.parse("Иссык-Куль и Нарын за неделю", 3);

        assertThat(r.regions()).containsExactly(Region.ISSYK_KUL, Region.NARYN);
        assertThat(r.params().region()).isNull();
        assertThat(r.params().days()).isEqualTo(7);
    }

    @Test
    void offTopicTextGivesEmptyParams() {
        TripParamsParser.Result r = parser.parse("привет", 3);

        assertThat(r.topic()).isEqualTo(TripTopic.NOT_TRIP);
        assertThat(r.params().days()).isNull();
        assertThat(r.params().budget()).isNull();
        assertThat(r.params().region()).isNull();
        assertThat(r.params().interests()).isEmpty();
    }
}
