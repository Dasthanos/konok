package konok.kg.konok.dto;

/** Один гид в результатах подбора: карточка, цена за весь тур и объяснение, почему он подходит. */
public record MatchedGuideDto(
        GuideDto guide,
        int totalPrice,
        String reason
) {
}
