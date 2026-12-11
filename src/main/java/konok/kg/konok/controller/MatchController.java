package konok.kg.konok.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import konok.kg.konok.dto.MatchRequest;
import konok.kg.konok.dto.MatchResponse;
import konok.kg.konok.service.Lang;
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
            description = "Пример: {\"text\": \"5 дней, лошади, юрты, $600, Нарын\", \"lang\": \"ru\"}. "
                    + "Возвращает разобранные параметры и гидов, которые укладываются в бюджет, с объяснением reason. "
                    + "lang — язык объяснений и подсказок: ru, en или ky; без него язык берётся по тексту запроса. "
                    + "Если гидов нет — guides пустой, в message подсказка. Отвечает 1–5 секунд.")
    @PostMapping("/api/match")
    public MatchResponse match(@Valid @RequestBody MatchRequest request) {
        String text = request.text().strip();
        return matchService.match(text, Lang.of(request.lang(), text));
    }
}
