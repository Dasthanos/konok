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
}
