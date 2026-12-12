package konok.kg.konok.service;

import konok.kg.konok.dto.BookingDto;
import konok.kg.konok.dto.CreateBookingRequest;
import konok.kg.konok.entity.Booking;
import konok.kg.konok.entity.BookingStatus;
import konok.kg.konok.entity.GuideProfile;
import konok.kg.konok.entity.Role;
import konok.kg.konok.entity.User;
import konok.kg.konok.exception.ApiException;
import konok.kg.konok.repository.BookingRepository;
import konok.kg.konok.repository.GuideProfileRepository;
import konok.kg.konok.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

/**
 * Брони и симуляция escrow (настоящих платежей нет).
 *
 *   PAID_HELD  — турист оплатил, деньги «заморожены» на платформе;
 *   COMPLETED  — гид завершил тур, деньги выплачены гиду минус 10% комиссии;
 *   CANCELLED  — бронь отменена, деньги возвращены туристу.
 *
 * Менять статус можно только из PAID_HELD, иначе 409.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BookingService {

    /** Сервер на Render живёт в UTC, а «сегодня» и время брони считаем по Бишкеку. */
    private static final ZoneId ZONE = ZoneId.of("Asia/Bishkek");
    private static final double COMMISSION_RATE = 0.10;

    private final BookingRepository bookingRepository;
    private final GuideProfileRepository guideRepository;
    private final ReviewRepository reviewRepository;
    private final CurrentUserService currentUser;

    /** Турист бронирует гида по его фиксированной цене. */
    @Transactional
    public BookingDto create(Long userId, CreateBookingRequest request) {
        User tourist = currentUser.require(userId, Role.TOURIST);

        if (request.startDate().isBefore(LocalDate.now(ZONE))) {
            throw ApiException.badRequest("Дата начала не может быть в прошлом");
        }
        GuideProfile guide = guideRepository.findById(request.guideId())
                .orElseThrow(() -> ApiException.notFound("Гид не найден"));

        // Цену считает сервер, а не клиент: так её нельзя подменить в запросе
        int totalPrice = guide.getPricePerDay() * request.days();
        int commission = (int) Math.round(totalPrice * COMMISSION_RATE);

        Booking booking = new Booking();
        booking.setTourist(tourist);
        booking.setGuide(guide);
        booking.setStartDate(request.startDate());
        booking.setDays(request.days());
        booking.setTotalPrice(totalPrice);
        booking.setCommission(commission);
        booking.setStatus(BookingStatus.PAID_HELD);
        booking.setCreatedAt(LocalDateTime.now(ZONE).truncatedTo(ChronoUnit.SECONDS));
        bookingRepository.save(booking);

        log.info("Бронь {}: турист {} → гид {}, {} дн., ${} (комиссия ${})",
                booking.getId(), tourist.getId(), guide.getId(), request.days(), totalPrice, commission);
        return BookingDto.from(booking, false);
    }

    /** Брони текущего туриста. */
    @Transactional(readOnly = true)
    public List<BookingDto> my(Long userId) {
        User tourist = currentUser.require(userId, Role.TOURIST);
        return toDtos(bookingRepository.findByTouristIdOrderByCreatedAtDescIdDesc(tourist.getId()));
    }

    /** Брони текущего гида. */
    @Transactional(readOnly = true)
    public List<BookingDto> guideBookings(Long userId) {
        GuideProfile profile = requireGuideProfile(userId);
        return toDtos(bookingRepository.findByGuideIdOrderByCreatedAtDescIdDesc(profile.getId()));
    }

    /** Гид завершает свой тур: PAID_HELD → COMPLETED, деньги уходят гиду. */
    @Transactional
    public BookingDto complete(Long userId, Long bookingId) {
        GuideProfile profile = requireGuideProfile(userId);
        Booking booking = findBooking(bookingId);

        if (!booking.getGuide().getId().equals(profile.getId())) {
            throw ApiException.forbidden("Это бронь другого гида");
        }
        return changeStatus(bookingId, BookingStatus.COMPLETED, "Завершить");
    }

    /** Турист или гид этой брони отменяет её: PAID_HELD → CANCELLED, деньги возвращаются туристу. */
    @Transactional
    public BookingDto cancel(Long userId, Long bookingId) {
        User user = currentUser.require(userId, Role.TOURIST, Role.GUIDE);
        Booking booking = findBooking(bookingId);

        boolean isTourist = booking.getTourist().getId().equals(user.getId());
        boolean isGuide = booking.getGuide().getUser().getId().equals(user.getId());
        if (!isTourist && !isGuide) {
            throw ApiException.forbidden("Это чужая бронь");
        }
        return changeStatus(bookingId, BookingStatus.CANCELLED, "Отменить");
    }

    // ---------- помощники ----------

    private GuideProfile requireGuideProfile(Long userId) {
        User guideUser = currentUser.require(userId, Role.GUIDE);
        return guideRepository.findByUserId(guideUser.getId())
                .orElseThrow(() -> ApiException.notFound("Профиль гида не найден"));
    }

    private Booking findBooking(Long bookingId) {
        return bookingRepository.findWithDetailsById(bookingId)
                .orElseThrow(() -> ApiException.notFound("Бронь не найдена"));
    }

    /**
     * Статус меняется только из PAID_HELD. Повторное завершение или отмена — 409.
     * Проверку и запись делает один UPDATE в базе, поэтому из двух одновременных запросов
     * («Завершить» от гида и «Отменить» от туриста) пройдёт только один.
     */
    private BookingDto changeStatus(Long bookingId, BookingStatus newStatus, String action) {
        if (bookingRepository.changeStatus(bookingId, BookingStatus.PAID_HELD, newStatus) == 0) {
            BookingStatus current = findBooking(bookingId).getStatus();
            throw ApiException.conflict(action + " можно только оплаченную бронь (сейчас статус " + current + ")");
        }
        log.info("Бронь {}: PAID_HELD → {}", bookingId, newStatus);
        return toDto(findBooking(bookingId)); // перечитываем из базы: UPDATE прошёл мимо объекта в памяти
    }

    private BookingDto toDto(Booking booking) {
        return BookingDto.from(booking, reviewRepository.existsByBookingId(booking.getId()));
    }

    private List<BookingDto> toDtos(List<Booking> bookings) {
        if (bookings.isEmpty()) {
            return List.of();
        }
        Set<Long> reviewed = reviewRepository.findReviewedBookingIds(bookings.stream().map(Booking::getId).toList());
        return bookings.stream()
                .map(b -> BookingDto.from(b, reviewed.contains(b.getId())))
                .toList();
    }
}
