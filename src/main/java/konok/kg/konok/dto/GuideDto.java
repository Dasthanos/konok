package konok.kg.konok.dto;

import konok.kg.konok.entity.GuideProfile;
import konok.kg.konok.entity.Region;

import java.util.Arrays;
import java.util.List;

/**
 * Гид в ответе API.
 * id = id профиля гида (его клиент передаёт как guideId в бронь), userId = id пользователя.
 * phone заполнен только в кабинете гида (/api/guides/me), в публичных списках он null.
 */
public record GuideDto(
        Long id,
        Long userId,
        String name,
        Region region,
        List<String> specialties,
        List<String> languages,
        int pricePerDay,
        String description,
        double rating,
        int reviewsCount,
        String phone
) {

    /** Публичная версия: без телефона. */
    public static GuideDto from(GuideProfile g) {
        return from(g, false);
    }

    public static GuideDto from(GuideProfile g, boolean withPhone) {
        return new GuideDto(
                g.getId(),
                g.getUser().getId(),
                g.getUser().getName(),
                g.getRegion(),
                splitCsv(g.getSpecialties()),
                splitCsv(g.getLanguages()),
                g.getPricePerDay(),
                g.getDescription(),
                Math.round(g.getRating() * 10) / 10.0, // в базе точное среднее, наружу 4.808 -> 4.8
                g.getReviewsCount(),
                withPhone ? g.getPhone() : null
        );
    }

    /** "horses, yurts" -> ["horses", "yurts"] */
    private static List<String> splitCsv(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
