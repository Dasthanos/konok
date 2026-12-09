package konok.kg.konok.service;

import konok.kg.konok.dto.RegionStatsDto;
import konok.kg.konok.entity.BookingStatus;
import konok.kg.konok.entity.Region;
import konok.kg.konok.repository.BookingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Статистика для дашборда: брони и деньги по областям. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatsService {

    private final BookingRepository bookingRepository;

    /**
     * Все 7 областей, даже без броней (с нулями), чтобы на графике всегда были все столбики.
     * Сначала области с большей выручкой.
     */
    public List<RegionStatsDto> regions() {
        Map<Region, RegionStatsDto> byRegion = new EnumMap<>(Region.class);
        for (var row : bookingRepository.statsByRegion(BookingStatus.CANCELLED)) {
            byRegion.put(row.getRegion(),
                    new RegionStatsDto(row.getRegion(), row.getBookings(), row.getRevenue(), row.getCommission()));
        }
        return Arrays.stream(Region.values())
                .map(r -> byRegion.getOrDefault(r, new RegionStatsDto(r, 0, 0, 0)))
                .sorted(Comparator.comparingLong(RegionStatsDto::revenue).reversed()) // при равенстве порядок как в Region
                .toList();
    }
}
