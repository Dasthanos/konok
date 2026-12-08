package konok.kg.konok.entity;

/**
 * Статус брони (симуляция escrow):
 * PAID_HELD  - турист оплатил, деньги заморожены;
 * COMPLETED  - тур прошёл, деньги выплачены гиду минус 10% комиссии;
 * CANCELLED  - бронь отменена, деньги вернулись туристу.
 */
public enum BookingStatus {
    PAID_HELD,
    COMPLETED,
    CANCELLED
}
