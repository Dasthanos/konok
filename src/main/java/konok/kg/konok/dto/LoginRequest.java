package konok.kg.konok.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Тело POST /api/auth/login.
 * name нужен только при первом входе нового туриста, может быть пустым.
 */
public record LoginRequest(
        @NotBlank(message = "укажите email")
        @Email(message = "некорректный email")
        String email,
        String name
) {
}
