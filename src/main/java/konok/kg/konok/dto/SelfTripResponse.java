package konok.kg.konok.dto;

import java.util.List;

/** Ответ POST /api/self-trip: что AI понял из текста и маршрут по дням. */
public record SelfTripResponse(TripParams params, List<TripDayDto> days) {
}
