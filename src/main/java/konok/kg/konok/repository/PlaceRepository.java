package konok.kg.konok.repository;

import konok.kg.konok.entity.Place;
import konok.kg.konok.entity.Region;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface PlaceRepository extends JpaRepository<Place, Long> {

    List<Place> findAllByOrderByIdAsc();

    List<Place> findByRegionOrderByIdAsc(Region region);

    /** Места нескольких областей: WHERE region IN (...). */
    List<Place> findByRegionInOrderByIdAsc(Collection<Region> regions);
}
