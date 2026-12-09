package konok.kg.konok.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Тело POST /api/self-trip: свободный текст туриста. */
public record SelfTripRequest(
        @NotBlank(message = "опишите поездку")
        @Size(max = 1000, message = "не длиннее 1000 символов")
        String text
) {
}
