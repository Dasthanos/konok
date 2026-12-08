package konok.kg.konok.repository;

import konok.kg.konok.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;

/** Готовые методы save, findById, findAll, count... Свои запросы добавим по мере надобности. */
public interface ReviewRepository extends JpaRepository<Review, Long> {
}
