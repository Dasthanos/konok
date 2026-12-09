package konok.kg.konok.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import konok.kg.konok.dto.GuideDto;
import konok.kg.konok.dto.UpdateGuideRequest;
import konok.kg.konok.entity.Region;
import konok.kg.konok.service.GuideService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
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

    // "/me" объявлен раньше "/{id}" только для читаемости: Spring и так выбирает точный путь, а не шаблон
    @Operation(summary = "Мой профиль (гид)", description = "Профиль текущего гида вместе с телефоном. Нужен X-User-Id гида.")
    @GetMapping("/me")
    public GuideDto me(@RequestHeader("X-User-Id") Long userId) {
        return guideService.me(userId);
    }

    @Operation(summary = "Изменить мой профиль (гид)",
            description = "Профиль меняется целиком: name, region, specialties, languages, pricePerDay, description, phone. "
                    + "Новая цена действует только для новых броней.")
    @PutMapping("/me")
    public GuideDto updateMe(@RequestHeader("X-User-Id") Long userId, @Valid @RequestBody UpdateGuideRequest request) {
        return guideService.updateMe(userId, request);
    }

    @Operation(summary = "Карточка гида", description = "id = id профиля гида (guideId). Телефон не отдаётся.")
    @GetMapping("/{id}")
    public GuideDto get(@PathVariable Long id) {
        return guideService.get(id);
    }
}
