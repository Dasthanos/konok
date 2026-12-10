package konok.kg.konok.dto;

import konok.kg.konok.entity.Region;

import java.util.List;

/**
 * Что AI (или запасной разбор) понял из текста туриста.
 * budget и region могут быть null: тогда фильтра по ним нет.
 * region — область, если турист назвал одну. Если назвал несколько («Иссык-Куль и Нарын»), region = null,
 * а гиды и места подбираются из всех названных областей.
 * days заполнен всегда (если в тексте нет срока, берём 3 дня, больше 30 не бывает),
 * кроме запросов не о поездке: тогда все поля null, interests пустой, а в ответе есть message.
 * Бюджет «$80 в день» приходит уже пересчитанным на всю поездку: 80 × days.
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
