package konok.kg.konok.dto;

/** Место в дне маршрута. note — короткий совет к месту (null, если AI был недоступен). */
public record TripStopDto(PlaceDto place, String note) {
}
