package konok.kg.konok.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * Тело POST /api/bookings. Цену НЕ передаём: сервер считает её сам по цене гида.
 * startDate в формате "2026-12-20".
 */
public record CreateBookingRequest(
        @NotNull(message = "укажите гида")
        Long guideId,

        @NotNull(message = "укажите дату начала")
        LocalDate startDate,

        @NotNull(message = "укажите число дней")
        @Min(value = 1, message = "минимум 1 день")
        @Max(value = 30, message = "максимум 30 дней")
        Integer days
) {
}
