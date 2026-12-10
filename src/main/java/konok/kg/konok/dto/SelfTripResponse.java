package konok.kg.konok.dto;

import java.util.List;

/**
 * Ответ POST /api/self-trip: что AI понял из текста и маршрут по дням.
 * message заполнен, только если текст не о поездке по Кыргызстану: тогда days пустой,
 * а в message подсказка, как описать поездку. В обычном ответе message = null.
 */
public record SelfTripResponse(TripParams params, List<TripDayDto> days, String message) {
}
