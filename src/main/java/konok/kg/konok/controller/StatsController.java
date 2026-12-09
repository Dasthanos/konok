package konok.kg.konok.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import konok.kg.konok.dto.RegionStatsDto;
import konok.kg.konok.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Статистика")
@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;

    @Operation(summary = "Брони и деньги по областям",
            description = "Все 7 областей, сначала с большей выручкой. Отменённые брони не считаются. "
                    + "revenue — сумма броней в долларах, commission — комиссия платформы.")
    @GetMapping("/regions")
    public List<RegionStatsDto> regions() {
        return statsService.regions();
    }
}
