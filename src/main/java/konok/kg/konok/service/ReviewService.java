package konok.kg.konok.service;

import konok.kg.konok.dto.CreateReviewRequest;
import konok.kg.konok.dto.ReviewDto;
import konok.kg.konok.entity.Booking;
import konok.kg.konok.entity.BookingStatus;
import konok.kg.konok.entity.GuideProfile;
import konok.kg.konok.entity.Review;
import konok.kg.konok.entity.Role;
import konok.kg.konok.entity.User;
import konok.kg.konok.exception.ApiException;
import konok.kg.konok.repository.BookingRepository;
import konok.kg.konok.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Отзывы. Оставить может только турист этой брони и только после завершения тура.
 * Один отзыв на бронь. После отзыва пересчитываем рейтинг гида.
 */
@Service
@RequiredArgsConstructor
public class ReviewService {

    private static final String ALREADY_REVIEWED = "Отзыв на эту бронь уже оставлен";

    private final CurrentUserService currentUser;
    private final BookingRepository bookingRepository;
    private final ReviewRepository reviewRepository;

    @Transactional
    public ReviewDto create(Long userId, CreateReviewRequest request) {
        User tourist = currentUser.require(userId, Role.TOURIST);
        Booking booking = bookingRepository.findWithDetailsById(request.bookingId())
                .orElseThrow(() -> ApiException.notFound("Бронь не найдена"));

        if (!booking.getTourist().getId().equals(tourist.getId())) {
            throw ApiException.forbidden("Это чужая бронь");
        }
        if (booking.getStatus() != BookingStatus.COMPLETED) {
            throw ApiException.conflict("Отзыв можно оставить только после завершения тура (сейчас статус "
                    + booking.getStatus() + ")");
        }
        if (reviewRepository.existsByBookingId(booking.getId())) {
            throw ApiException.conflict(ALREADY_REVIEWED);
        }

        Review review = new Review();
        review.setBooking(booking);
        review.setRating(request.rating());
        review.setText(request.text() == null || request.text().isBlank() ? null : request.text().strip());
        try {
            // flush сразу: если два запроса пришли одновременно (двойной клик),
            // второй упрётся в unique по booking_id, и мы ответим 409, а не 500
            reviewRepository.saveAndFlush(review);
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict(ALREADY_REVIEWED);
        }

        addToRating(booking.getGuide(), request.rating());
        // save() для гида не нужен: изменения сохранятся сами в конце транзакции
        return ReviewDto.from(review);
    }

    /**
     * Новое среднее без пересчёта всех отзывов: (рейтинг × число отзывов + новая оценка) / (число + 1).
     * Храним точное значение, округляем до десятых только в ответе API (GuideDto).
     */
    private static void addToRating(GuideProfile guide, int rating) {
        int count = guide.getReviewsCount();
        guide.setRating((guide.getRating() * count + rating) / (count + 1));
        guide.setReviewsCount(count + 1);
    }
}
