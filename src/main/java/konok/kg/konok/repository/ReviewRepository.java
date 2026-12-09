package konok.kg.konok.repository;

import konok.kg.konok.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Set;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    boolean existsByBookingId(Long bookingId);

    /** Из переданных броней — те, на которые уже есть отзыв. Один запрос на весь список. */
    @Query("select r.booking.id from Review r where r.booking.id in :bookingIds")
    Set<Long> findReviewedBookingIds(@Param("bookingIds") Collection<Long> bookingIds);
}
