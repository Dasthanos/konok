package konok.kg.konok.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Тело POST /api/self-trip: свободный текст туриста и, по желанию, язык ответа. */
public record SelfTripRequest(
        @NotBlank(message = "опишите поездку")
        @Size(max = 1000, message = "не длиннее 1000 символов")
        String text,

        @Schema(description = "Язык названий дней (title), советов (note) и подсказок: ru, en или ky (язык сайта). "
                + "Необязательно: без него язык определяется по тексту запроса.",
                allowableValues = {"ru", "en", "ky"}, example = "ru")
        String lang
) {
}
