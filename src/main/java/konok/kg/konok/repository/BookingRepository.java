package konok.kg.konok.repository;

import konok.kg.konok.entity.Booking;
import org.springframework.data.jpa.repository.JpaRepository;

/** Готовые методы save, findById, findAll, count... Свои запросы добавим по мере надобности. */
public interface BookingRepository extends JpaRepository<Booking, Long> {
}
