package konok.kg.konok.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Бронь тура. Цена фиксированная: totalPrice = pricePerDay * days,
 * commission = 10% от totalPrice. Всё считает сервер.
 */
@Entity
@Table(name = "bookings")
@Getter
@Setter
@NoArgsConstructor
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "tourist_id", nullable = false)
    private User tourist;

    @ManyToOne(optional = false)
    @JoinColumn(name = "guide_id", nullable = false)
    private GuideProfile guide;

    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private int days;

    /** Сумма в долларах, которую заплатил турист. */
    @Column(nullable = false)
    private int totalPrice;

    /** Комиссия платформы в долларах (10%). */
    @Column(nullable = false)
    private int commission;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status;

    @Column(nullable = false)
    private LocalDateTime createdAt;
}
