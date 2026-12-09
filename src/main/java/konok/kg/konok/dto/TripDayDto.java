package konok.kg.konok.dto;

import java.util.List;

/** Один день маршрута. places может быть пустым: это свободный день. */
public record TripDayDto(int day, String title, List<TripStopDto> places) {
}
