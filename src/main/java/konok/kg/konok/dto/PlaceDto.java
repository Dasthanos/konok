package konok.kg.konok.dto;

import konok.kg.konok.entity.Place;
import konok.kg.konok.entity.Region;

/** Место в ответе API. promoted = true: место помечается «Рекомендуем» (реклама). */
public record PlaceDto(
        Long id,
        String name,
        Region region,
        String type,
        String description,
        double lat,
        double lng,
        boolean promoted
) {

    public static PlaceDto from(Place p) {
        return new PlaceDto(p.getId(), p.getName(), p.getRegion(), p.getType(),
                p.getDescription(), p.getLat(), p.getLng(), p.isPromoted());
    }
}
