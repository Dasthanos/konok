package konok.kg.konok.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import konok.kg.konok.dto.PlaceDto;
import konok.kg.konok.entity.Region;
import konok.kg.konok.service.PlaceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Места")
@RestController
@RequestMapping("/api/places")
@RequiredArgsConstructor
public class PlaceController {

    private final PlaceService placeService;

    @Operation(summary = "Список мест", description = "region необязателен, например ISSYK_KUL.")
    @GetMapping
    public List<PlaceDto> list(@RequestParam(required = false) Region region) {
        return placeService.list(region);
    }
}
