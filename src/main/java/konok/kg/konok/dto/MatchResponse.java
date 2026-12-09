package konok.kg.konok.dto;

import java.util.List;

/**
 * Ответ POST /api/match.
 * message заполнен, только если гидов не нашлось (подсказка, что поменять в запросе).
 */
public record MatchResponse(
        TripParams params,
        List<MatchedGuideDto> guides,
        String message
) {
}
