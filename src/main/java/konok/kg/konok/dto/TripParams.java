package konok.kg.konok.dto;

import konok.kg.konok.entity.Region;

import java.util.List;

/**
 * Что AI (или запасной разбор) понял из текста туриста.
 * budget и region могут быть null: тогда фильтра по ним нет.
 * days в ответе /api/match всегда заполнен: если в тексте нет срока, берём 3 дня.
 */
public record TripParams(
        Integer days,
        Integer budget,
        Region region,
        List<String> interests
) {

    public TripParams withDays(int newDays) {
        return new TripParams(newDays, budget, region, interests);
    }
}
