package konok.kg.konok.repository;

import konok.kg.konok.entity.Booking;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    // @EntityGraph: бронь, турист, гид и пользователь гида грузятся одним запросом с JOIN,
    // иначе на каждую бронь было бы ещё 3 запроса (проблема N+1).

    /** Брони туриста, новые сверху. */
    @EntityGraph(attributePaths = {"tourist", "guide", "guide.user"})
    List<Booking> findByTouristIdOrderByCreatedAtDescIdDesc(Long touristId);

    /** Брони гида (guideId = id профиля), новые сверху. */
    @EntityGraph(attributePaths = {"tourist", "guide", "guide.user"})
    List<Booking> findByGuideIdOrderByCreatedAtDescIdDesc(Long guideId);

    /** Одна бронь со всеми связями. */
    @EntityGraph(attributePaths = {"tourist", "guide", "guide.user"})
    Optional<Booking> findWithDetailsById(Long id);
}
