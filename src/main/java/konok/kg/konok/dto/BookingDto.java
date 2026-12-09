package konok.kg.konok.dto;

import konok.kg.konok.entity.Booking;
import konok.kg.konok.entity.BookingStatus;
import konok.kg.konok.entity.Region;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Бронь в ответе API. guideId = id профиля гида.
 * guidePhone виден только участникам брони: туристу после оплаты и самому гиду.
 * guidePayout = totalPrice - commission: сколько получит гид после завершения тура.
 * hasReview = турист уже оставил отзыв (тогда кнопку «Оставить отзыв» не показываем).
 */
public record BookingDto(
        Long id,
        Long guideId,
        String guideName,
        String guidePhone,
        Region region,
        Long touristId,
        String touristName,
        LocalDate startDate,
        int days,
        int totalPrice,
        int commission,
        int guidePayout,
        BookingStatus status,
        LocalDateTime createdAt,
        boolean hasReview
) {

    public static BookingDto from(Booking b, boolean hasReview) {
        return new BookingDto(
                b.getId(),
                b.getGuide().getId(),
                b.getGuide().getUser().getName(),
                b.getGuide().getPhone(),
                b.getGuide().getRegion(),
                b.getTourist().getId(),
                b.getTourist().getName(),
                b.getStartDate(),
                b.getDays(),
                b.getTotalPrice(),
                b.getCommission(),
                b.getTotalPrice() - b.getCommission(),
                b.getStatus(),
                b.getCreatedAt(),
                hasReview
        );
    }
}
