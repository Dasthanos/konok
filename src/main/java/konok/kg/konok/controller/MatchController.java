package konok.kg.konok.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import konok.kg.konok.dto.MatchRequest;
import konok.kg.konok.dto.MatchResponse;
import konok.kg.konok.service.MatchService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Подбор гида")
@RestController
@RequiredArgsConstructor
public class MatchController {

    private final MatchService matchService;

    @Operation(summary = "AI-подбор гидов по тексту",
            description = "Пример: {\"text\": \"5 дней, лошади, юрты, $600, Нарын\"}. "
                    + "Возвращает разобранные параметры и гидов, которые укладываются в бюджет, с объяснением reason. "
                    + "Если гидов нет — guides пустой, в message подсказка. Отвечает 1–5 секунд.")
    @PostMapping("/api/match")
    public MatchResponse match(@Valid @RequestBody MatchRequest request) {
        return matchService.match(request.text().strip());
    }
}
