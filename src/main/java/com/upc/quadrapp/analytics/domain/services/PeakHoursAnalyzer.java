package com.upc.quadrapp.analytics.domain.services;

import com.upc.quadrapp.analytics.domain.model.valueobjects.HourlySlot;
import com.upc.quadrapp.analytics.domain.model.valueobjects.OccupancyBucket;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Finds the periods of highest demand (US22) from hourly occupancy: every hour of the period is
 * grouped by weekday and hour, and the slots are ranked by their average occupancy.
 * <p>
 * The analysis needs {@link #MINIMUM_DAYS} distinct days with data; with fewer, a single unusual
 * day would decide the peaks, so the result reports insufficient data instead (scenario 3).
 */
public class PeakHoursAnalyzer {

    public static final int MINIMUM_DAYS = 3;
    public static final int PEAK_COUNT = 5;

    public Result analyze(List<OccupancyBucket> hourlyBuckets) {
        int daysWithData = daysWithData(hourlyBuckets);
        if (daysWithData < MINIMUM_DAYS) {
            return new Result(false, daysWithData, List.of(), List.of());
        }
        List<HourlySlot> profile = profile(hourlyBuckets);
        List<HourlySlot> peaks = profile.stream()
                .sorted(Comparator.comparing(HourlySlot::averageOccupancyPct).reversed()
                        .thenComparing(HourlySlot::dayOfWeek)
                        .thenComparingInt(HourlySlot::hour))
                .limit(PEAK_COUNT)
                .toList();
        return new Result(true, daysWithData, peaks, profile);
    }

    /** Number of distinct local days with at least one hourly bucket. */
    public int daysWithData(List<OccupancyBucket> hourlyBuckets) {
        return (int) hourlyBuckets.stream()
                .map(bucket -> bucket.start().toLocalDate())
                .distinct()
                .count();
    }

    /**
     * Average occupancy of every weekday-hour slot with data, ordered by weekday and hour, with
     * the days each slot had data (the demand patterns).
     */
    public List<HourlySlot> profile(List<OccupancyBucket> hourlyBuckets) {
        Map<SlotKey, List<OccupancyBucket>> bySlot = hourlyBuckets.stream()
                .collect(Collectors.groupingBy(
                        bucket -> new SlotKey(bucket.start().getDayOfWeek(), bucket.start().getHour()),
                        TreeMap::new,
                        Collectors.toList()
                ));
        return bySlot.entrySet().stream()
                .map(entry -> new HourlySlot(
                        entry.getKey().dayOfWeek(),
                        entry.getKey().hour(),
                        average(entry.getValue()),
                        (int) entry.getValue().stream().map(bucket -> bucket.start().toLocalDate()).distinct().count()
                ))
                .toList();
    }

    private static BigDecimal average(List<OccupancyBucket> buckets) {
        BigDecimal sum = buckets.stream()
                .map(OccupancyBucket::averageOccupancyPct)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(buckets.size()), 2, RoundingMode.HALF_UP);
    }

    private record SlotKey(DayOfWeek dayOfWeek, int hour) implements Comparable<SlotKey> {
        @Override
        public int compareTo(SlotKey other) {
            int byDay = dayOfWeek.compareTo(other.dayOfWeek);
            return byDay != 0 ? byDay : Integer.compare(hour, other.hour);
        }
    }

    public record Result(boolean sufficientData, int daysWithData, List<HourlySlot> peaks, List<HourlySlot> profile) {}
}
