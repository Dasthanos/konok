package konok.kg.konok.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import konok.kg.konok.dto.BookingDto;
import konok.kg.konok.dto.CreateBookingRequest;
import konok.kg.konok.service.BookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Брони. Все методы требуют заголовок X-User-Id (id из ответа логина).
 */
@Tag(name = "Брони")
@RestController
@RequiredArgsConstructor
public class BookingController {

    private static final String USER_HEADER = "X-User-Id";

    private final BookingService bookingService;

    @Operation(summary = "Забронировать гида (турист)",
            description = "Цену считает сервер: totalPrice = pricePerDay × days, комиссия 10%. Статус сразу PAID_HELD.")
    @PostMapping("/api/bookings")
    public BookingDto create(@Parameter(description = "id туриста из логина") @RequestHeader(USER_HEADER) Long userId,
                             @Valid @RequestBody CreateBookingRequest request) {
        return bookingService.create(userId, request);
    }

    @Operation(summary = "Мои брони (турист)", description = "Новые сверху.")
    @GetMapping("/api/bookings/my")
    public List<BookingDto> my(@RequestHeader(USER_HEADER) Long userId) {
        return bookingService.my(userId);
    }

    @Operation(summary = "Брони гида (гид)", description = "Новые сверху.")
    @GetMapping("/api/guide/bookings")
    public List<BookingDto> guideBookings(@RequestHeader(USER_HEADER) Long userId) {
        return bookingService.guideBookings(userId);
    }

    @Operation(summary = "Завершить тур (гид этой брони)",
            description = "PAID_HELD → COMPLETED: деньги выплачены гиду (guidePayout). Из другого статуса — 409.")
    @PostMapping("/api/bookings/{id}/complete")
    public BookingDto complete(@RequestHeader(USER_HEADER) Long userId, @PathVariable Long id) {
        return bookingService.complete(userId, id);
    }

    @Operation(summary = "Отменить бронь (турист или гид этой брони)",
            description = "PAID_HELD → CANCELLED: деньги возвращены туристу. Из другого статуса — 409.")
    @PostMapping("/api/bookings/{id}/cancel")
    public BookingDto cancel(@RequestHeader(USER_HEADER) Long userId, @PathVariable Long id) {
        return bookingService.cancel(userId, id);
    }
}
