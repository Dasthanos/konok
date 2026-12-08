package konok.kg.konok.service;

import konok.kg.konok.dto.GuideDto;
import konok.kg.konok.entity.Region;
import konok.kg.konok.exception.ApiException;
import konok.kg.konok.repository.GuideProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Публичные данные о гидах: список и карточка. Телефон здесь не отдаём. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GuideService {

    private final GuideProfileRepository guideRepository;

    /** region == null: все гиды. Сортировка по рейтингу, лучшие сверху. */
    public List<GuideDto> list(Region region) {
        var guides = (region == null)
                ? guideRepository.findAllByOrderByRatingDesc()
                : guideRepository.findByRegionOrderByRatingDesc(region);
        return guides.stream().map(GuideDto::from).toList();
    }

    public GuideDto get(Long id) {
        return guideRepository.findById(id)
                .map(GuideDto::from)
                .orElseThrow(() -> ApiException.notFound("Гид не найден"));
    }
}
