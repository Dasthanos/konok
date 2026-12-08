package konok.kg.konok.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import konok.kg.konok.dto.GuideDto;
import konok.kg.konok.entity.Region;
import konok.kg.konok.service.GuideService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Гиды")
@RestController
@RequestMapping("/api/guides")
@RequiredArgsConstructor
public class GuideController {

    private final GuideService guideService;

    @Operation(summary = "Список гидов", description = "Сортировка по рейтингу. region необязателен, например NARYN.")
    @GetMapping
    public List<GuideDto> list(@RequestParam(required = false) Region region) {
        return guideService.list(region);
    }

    @Operation(summary = "Карточка гида", description = "id = id профиля гида (guideId). Телефон не отдаётся.")
    @GetMapping("/{id}")
    public GuideDto get(@PathVariable Long id) {
        return guideService.get(id);
    }
}
