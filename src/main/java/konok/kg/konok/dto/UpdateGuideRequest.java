package konok.kg.konok.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import konok.kg.konok.entity.Region;

import java.util.List;

/**
 * Тело PUT /api/guides/me: гид меняет свой профиль целиком.
 * specialties — коды интересов (horses, yurts...), languages — коды языков (ru, en, ky...).
 * Новая цена действует только для новых броней, старые сохраняют свою сумму.
 */
public record UpdateGuideRequest(
        @NotBlank(message = "укажите имя")
        @Size(max = 100, message = "имя не длиннее 100 символов")
        String name,

        @NotNull(message = "укажите область")
        Region region,

        @NotEmpty(message = "укажите хотя бы одну специализацию")
        List<String> specialties,

        @NotEmpty(message = "укажите хотя бы один язык")
        List<String> languages,

        @NotNull(message = "укажите цену за день")
        @Min(value = 1, message = "цена должна быть больше 0")
        @Max(value = 1000, message = "цена не больше $1000 в день")
        Integer pricePerDay,

        @Size(max = 1000, message = "описание не длиннее 1000 символов")
        String description,

        @Size(max = 30, message = "телефон не длиннее 30 символов")
        String phone
) {
}
