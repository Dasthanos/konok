package konok.kg.konok.dto;

import konok.kg.konok.entity.Region;

/**
 * Статистика одной области для дашборда.
 * bookings — число броней, revenue — сумма totalPrice, commission — комиссия платформы (10%).
 * Отменённые брони не считаются.
 */
public record RegionStatsDto(Region region, long bookings, long revenue, long commission) {
}
