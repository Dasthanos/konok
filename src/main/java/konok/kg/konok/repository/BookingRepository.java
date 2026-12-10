package konok.kg.konok.repository;

import konok.kg.konok.entity.Booking;
import konok.kg.konok.entity.BookingStatus;
import konok.kg.konok.entity.Region;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    /**
     * Меняет статус, только если сейчас он from. Возвращает число изменённых строк: 1 — успех, 0 — статус уже другой.
     * Проверка и запись в одном UPDATE: если гид жмёт «Завершить», а турист в ту же секунду «Отменить»,
     * пройдёт только один из запросов, второй получит 409.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Booking b set b.status = :to where b.id = :id and b.status = :from")
    int changeStatus(@Param("id") Long id, @Param("from") BookingStatus from, @Param("to") BookingStatus to);

    /** Строка статистики: одна область. Spring сам заполнит её по псевдонимам из запроса (as region ...). */
    interface RegionStatsRow {
        Region getRegion();

        long getBookings();

        long getRevenue();

        long getCommission();
    }

    /**
     * Брони и деньги по областям одним SQL-запросом с GROUP BY.
     * Область брони = область гида. Брони со статусом exclude (отменённые) не считаем: деньги вернулись туристу.
     */
    @Query("""
            select b.guide.region as region,
                   count(b) as bookings,
                   coalesce(sum(b.totalPrice), 0) as revenue,
                   coalesce(sum(b.commission), 0) as commission
            from Booking b
            where b.status <> :exclude
            group by b.guide.region
            """)
    List<RegionStatsRow> statsByRegion(@Param("exclude") BookingStatus exclude);
}
