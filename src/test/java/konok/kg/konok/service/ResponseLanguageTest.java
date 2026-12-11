package konok.kg.konok.service;

import konok.kg.konok.dto.MatchResponse;
import konok.kg.konok.dto.SelfTripResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * В тестах AI выключен (пустой ключ), поэтому работают шаблоны запасного режима.
 * Проверяем, что и они пишут на языке lang, а не на языке текста запроса.
 */
@SpringBootTest
class ResponseLanguageTest {

    @Autowired
    private MatchService matchService;

    @Autowired
    private SelfTripService selfTripService;

    @Test
    void templateReasonsFollowLang() {
        String text = "5 дней, лошади, юрты, $600, Нарын";

        assertThat(firstReason(text, Lang.RU)).startsWith("Совпадает с вашими интересами: конные туры, юрты.");
        assertThat(firstReason(text, Lang.EN)).startsWith("Matches your interests: horse riding, yurts.")
                .endsWith("5 days — $400, within your $600 budget.");
        assertThat(firstReason(text, Lang.KY)).startsWith("Кызыкчылыктарыңызга туура келет: атчан турлар, боз үйлөр.")
                .endsWith("5 күн — $400, $600 бюджетке батат.");
    }

    @Test
    void hintsFollowLang() {
        MatchResponse match = matchService.match("привет", Lang.EN);
        assertThat(match.guides()).isEmpty();
        assertThat(match.message()).startsWith("I match travellers with local guides");

        SelfTripResponse route = selfTripService.build("привет", Lang.KY);
        assertThat(route.days()).isEmpty();
        assertThat(route.message()).startsWith("Мен Кыргызстан боюнча маршрут түзөм.");
    }

    @Test
    void freeDaysFollowLang() {
        // В Таласе 4 места: на 10 дней их не хватит, часть дней будет свободной
        SelfTripResponse route = selfTripService.build("10 дней в Таласе", Lang.KY);

        assertThat(route.days()).hasSize(10);
        assertThat(route.days()).filteredOn(d -> d.places().isEmpty())
                .isNotEmpty()
                .allSatisfy(d -> assertThat(d.title()).isEqualTo("Эркин күн"));
    }

    @Test
    void kyrgyzExampleWorksWithoutLangAndWithoutAi() {
        String text = "5 күн, ат минүү, боз үйлөр, $600, Нарын";
        MatchResponse r = matchService.match(text, Lang.of(null, text));

        assertThat(r.params().days()).isEqualTo(5);
        assertThat(r.guides().get(0).reason())
                .startsWith("Кызыкчылыктарыңызга туура келет: атчан турлар, боз үйлөр.")
                .endsWith("5 күн — $400, $600 бюджетке батат.");
    }

    private String firstReason(String text, Lang lang) {
        return matchService.match(text, lang).guides().get(0).reason();
    }
}
