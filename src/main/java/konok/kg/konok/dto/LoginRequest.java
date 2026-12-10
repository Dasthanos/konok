package konok.kg.konok.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Тело POST /api/auth/login.
 * name нужен только при первом входе нового туриста, может быть пустым.
 */
public record LoginRequest(
        @NotBlank(message = "укажите email")
        @Email(message = "некорректный email")
        @Size(max = 254, message = "email длиннее 254 символов")
        String email,
        @Size(max = 100, message = "имя длиннее 100 символов")
        String name
) {
}
