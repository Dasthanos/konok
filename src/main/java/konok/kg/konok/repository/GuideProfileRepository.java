package konok.kg.konok.repository;

import konok.kg.konok.entity.GuideProfile;
import konok.kg.konok.entity.Region;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GuideProfileRepository extends JpaRepository<GuideProfile, Long> {

    // @EntityGraph("user"): гид и его пользователь грузятся одним запросом с JOIN,
    // а не отдельным запросом на каждого гида (проблема N+1).

    /** Все гиды, сначала с лучшим рейтингом. */
    @EntityGraph(attributePaths = "user")
    List<GuideProfile> findAllByOrderByRatingDesc();

    /** Гиды одной области, сначала с лучшим рейтингом. */
    @EntityGraph(attributePaths = "user")
    List<GuideProfile> findByRegionOrderByRatingDesc(Region region);

    // Для подбора: «pricePerDay * days <= budget» — то же самое, что «pricePerDay <= budget / days»
    // (все цены в целых долларах). Spring Data строит SQL прямо из имени метода:
    // WHERE price_per_day <= ? [AND region = ?] ORDER BY rating DESC LIMIT 10

    /** До 10 гидов по всей стране с ценой в день не выше maxPricePerDay. */
    @EntityGraph(attributePaths = "user")
    List<GuideProfile> findTop10ByPricePerDayLessThanEqualOrderByRatingDesc(int maxPricePerDay);

    /** То же, но только в одной области. */
    @EntityGraph(attributePaths = "user")
    List<GuideProfile> findTop10ByRegionAndPricePerDayLessThanEqualOrderByRatingDesc(Region region, int maxPricePerDay);
}
