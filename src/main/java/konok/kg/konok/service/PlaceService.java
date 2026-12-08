package konok.kg.konok.service;

import konok.kg.konok.dto.PlaceDto;
import konok.kg.konok.entity.Region;
import konok.kg.konok.repository.PlaceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlaceService {

    private final PlaceRepository placeRepository;

    /** region == null: все места. */
    public List<PlaceDto> list(Region region) {
        var places = (region == null)
                ? placeRepository.findAllByOrderByIdAsc()
                : placeRepository.findByRegionOrderByIdAsc(region);
        return places.stream().map(PlaceDto::from).toList();
    }
}
