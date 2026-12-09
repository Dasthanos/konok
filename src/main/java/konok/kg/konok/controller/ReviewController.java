package konok.kg.konok.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import konok.kg.konok.dto.CreateReviewRequest;
import konok.kg.konok.dto.ReviewDto;
import konok.kg.konok.service.ReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Отзывы")
@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @Operation(summary = "Оставить отзыв (турист)",
            description = "Только на свою бронь в статусе COMPLETED, один отзыв на бронь. "
                    + "rating от 1 до 5, text необязателен. Рейтинг гида пересчитывается сразу.")
    @PostMapping
    public ReviewDto create(@RequestHeader("X-User-Id") Long userId, @Valid @RequestBody CreateReviewRequest request) {
        return reviewService.create(userId, request);
    }
}
