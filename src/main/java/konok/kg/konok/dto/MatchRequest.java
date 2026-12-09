package konok.kg.konok.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Тело POST /api/match: свободный текст туриста. */
public record MatchRequest(
        @NotBlank(message = "опишите поездку")
        @Size(max = 1000, message = "не длиннее 1000 символов")
        String text
) {
}
