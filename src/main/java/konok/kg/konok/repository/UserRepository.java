package konok.kg.konok.repository;

import konok.kg.konok.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

/** Готовые методы save, findById, findAll, count... Свои запросы добавим по мере надобности. */
public interface UserRepository extends JpaRepository<User, Long> {
}
