package konok.kg.konok.repository;

import konok.kg.konok.entity.GuideProfile;
import konok.kg.konok.entity.Region;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface GuideProfileRepository extends JpaRepository<GuideProfile, Long> {

    // @EntityGraph("user"): гид и его пользователь грузятся одним запросом с JOIN,
    // а не отдельным запросом на каждого гида (проблема N+1).

    // ...IdAsc в конце имени: при равном рейтинге порядок всегда один и тот же (по id).
    // Без этого Postgres может отдавать гидов с одинаковым рейтингом то в одном, то в другом порядке.

    /** Все гиды, сначала с лучшим рейтингом. */
    @EntityGraph(attributePaths = "user")
    List<GuideProfile> findAllByOrderByRatingDescIdAsc();

    /** Гиды одной области, сначала с лучшим рейтингом. */
    @EntityGraph(attributePaths = "user")
    List<GuideProfile> findByRegionOrderByRatingDescIdAsc(Region region);

    // Для подбора: «pricePerDay * days <= budget» — то же самое, что «pricePerDay <= budget / days»
    // (все цены в целых долларах). Spring Data строит SQL прямо из имени метода:
    // WHERE price_per_day <= ? [AND region = ?] ORDER BY rating DESC, id ASC LIMIT 10

    /** До 10 гидов по всей стране с ценой в день не выше maxPricePerDay. */
    @EntityGraph(attributePaths = "user")
    List<GuideProfile> findTop10ByPricePerDayLessThanEqualOrderByRatingDescIdAsc(int maxPricePerDay);

    /** То же, но только в названных областях (одной или нескольких): WHERE region IN (...). */
    @EntityGraph(attributePaths = "user")
    List<GuideProfile> findTop10ByRegionInAndPricePerDayLessThanEqualOrderByRatingDescIdAsc(Collection<Region> regions,
                                                                                         int maxPricePerDay);

    /** Профиль гида по id его пользователя (из заголовка X-User-Id). */
    @EntityGraph(attributePaths = "user")
    Optional<GuideProfile> findByUserId(Long userId);

    /**
     * Добавляет оценку к рейтингу одним UPDATE: (рейтинг × число отзывов + оценка) / (число + 1).
     * База считает это атомарно: два отзыва одному гиду в одну секунду не затрут друг друга
     * (при «прочитать — посчитать в Java — записать» одна из оценок могла потеряться).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update GuideProfile g
            set g.rating = (g.rating * g.reviewsCount + :rating) / (g.reviewsCount + 1),
                g.reviewsCount = g.reviewsCount + 1
            where g.id = :id
            """)
    int addRating(@Param("id") Long id, @Param("rating") double rating);
}
