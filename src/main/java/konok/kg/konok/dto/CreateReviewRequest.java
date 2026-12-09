package konok.kg.konok.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Тело POST /api/reviews. text необязателен: можно поставить только оценку. */
public record CreateReviewRequest(
        @NotNull(message = "укажите бронь")
        Long bookingId,

        @NotNull(message = "поставьте оценку")
        @Min(value = 1, message = "оценка от 1 до 5")
        @Max(value = 5, message = "оценка от 1 до 5")
        Integer rating,

        @Size(max = 2000, message = "отзыв не длиннее 2000 символов")
        String text
) {
}
