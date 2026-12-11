package konok.kg.konok.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LangTest {

    @Test
    void langFromRequestWinsOverTextLanguage() {
        assertThat(Lang.of("ky", "5 дней, лошади, Нарын")).isEqualTo(Lang.KY);
        assertThat(Lang.of("en", "5 дней, лошади, Нарын")).isEqualTo(Lang.EN);
        assertThat(Lang.of("ru", "5 days, horses, Naryn")).isEqualTo(Lang.RU);
    }

    @Test
    void codeIsReadLeniently() {
        assertThat(Lang.of(" KY ", "hello")).isEqualTo(Lang.KY);
        assertThat(Lang.of("en-US", "привет")).isEqualTo(Lang.EN);
    }

    @Test
    void withoutKnownCodeLanguageComesFromText() {
        assertThat(Lang.of(null, "5 дней, Нарын")).isEqualTo(Lang.RU);
        assertThat(Lang.of(null, "5 days, Naryn")).isEqualTo(Lang.EN);
        assertThat(Lang.of("", "5 days, Naryn")).isEqualTo(Lang.EN);
        assertThat(Lang.of("de", "5 дней, Нарын")).isEqualTo(Lang.RU);
    }

    @Test
    void kyrgyzTextIsRecognizedWithoutCode() {
        assertThat(Lang.of(null, "5 күн, ат минүү, боз үйлөр, $600, Нарын")).isEqualTo(Lang.KY);
        assertThat(Lang.of(null, "Ысык-Көлдө 3 күн, каньондор жана көл")).isEqualTo(Lang.KY);
    }

    @Test
    void kyrgyzPlaceNamesDoNotMakeRussianTextKyrgyz() {
        assertThat(Lang.of(null, "3 дня на Ысык-Көле, каньоны и озеро")).isEqualTo(Lang.RU);
        assertThat(Lang.of(null, "Хочу на Соң-Көл, юрты и лошади")).isEqualTo(Lang.RU);
        assertThat(Lang.of(null, "хочу попробовать бешбармак и кымыз, жить в боз үй")).isEqualTo(Lang.RU);
    }
}
