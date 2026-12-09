package konok.kg.konok.dto;

import konok.kg.konok.entity.Review;

/** Отзыв в ответе API. guideId — id профиля гида, как везде. */
public record ReviewDto(Long id, Long bookingId, Long guideId, int rating, String text) {

    public static ReviewDto from(Review r) {
        return new ReviewDto(r.getId(), r.getBooking().getId(), r.getBooking().getGuide().getId(),
                r.getRating(), r.getText());
    }
}
