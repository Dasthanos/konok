package konok.kg.konok.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Профиль гида. У каждого гида есть User (имя, email) и этот профиль (регион, цена...).
 * В API поле "guideId" всегда означает id этого профиля, а не id пользователя.
 */
@Entity
@Table(name = "guide_profiles")
@Getter
@Setter
@NoArgsConstructor
public class GuideProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Region region;

    /** Теги через запятую: "horses,yurts". В DTO отдаём списком. */
    @Column(nullable = false)
    private String specialties;

    /** Коды языков через запятую: "ru,en,ky". */
    @Column(nullable = false)
    private String languages;

    /** Цена в долларах США за один день. */
    @Column(nullable = false)
    private int pricePerDay;

    @Column(length = 1000)
    private String description;

    private double rating;

    private int reviewsCount;

    private String phone;
}
