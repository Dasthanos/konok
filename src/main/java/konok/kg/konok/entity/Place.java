package konok.kg.konok.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Место для маршрута «Самостоятельно». AI строит маршрут только из этой таблицы.
 * promoted = true означает рекламу: место помечается «Рекомендуем».
 */
@Entity
@Table(name = "places")
@Getter
@Setter
@NoArgsConstructor
public class Place {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Region region;

    /** lake, mountain, canyon, waterfall, nature, history, culture, city, yurt_camp, food */
    @Column(nullable = false)
    private String type;

    @Column(length = 1000)
    private String description;

    private double lat;

    private double lng;

    private boolean promoted;
}
