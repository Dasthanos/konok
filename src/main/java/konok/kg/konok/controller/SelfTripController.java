package konok.kg.konok.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import konok.kg.konok.dto.SelfTripRequest;
import konok.kg.konok.dto.SelfTripResponse;
import konok.kg.konok.service.SelfTripService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Самостоятельно")
@RestController
@RequestMapping("/api/self-trip")
@RequiredArgsConstructor
public class SelfTripController {

    private final SelfTripService selfTripService;

    @Operation(summary = "Маршрут по дням",
            description = "AI строит маршрут только из мест нашей базы. Отвечает 2–10 секунд. "
                    + "Если в тексте нет срока — 3 дня, максимум 14. "
                    + "Пустой places у дня — свободный день. note может быть null, если AI недоступен.")
    @PostMapping
    public SelfTripResponse build(@Valid @RequestBody SelfTripRequest request) {
        return selfTripService.build(request.text());
    }
}
