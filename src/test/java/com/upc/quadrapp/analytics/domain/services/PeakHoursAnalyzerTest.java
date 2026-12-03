package com.upc.quadrapp.analytics.domain.services;

import com.upc.quadrapp.analytics.domain.model.valueobjects.AnalysisPeriod;
import com.upc.quadrapp.analytics.domain.model.valueobjects.HourlySlot;
import com.upc.quadrapp.analytics.domain.model.valueobjects.OccupancyBucket;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PeakHoursAnalyzerTest {

    private final PeakHoursAnalyzer analyzer = new PeakHoursAnalyzer();

    @Test
    void ranksTheWeekdayHoursByAverageOccupancy() {
        List<OccupancyBucket> hourly = new ArrayList<>();
        // Mondays 2026-11-02, 09 and 16: 09:00 is the busiest hour, 08:00 the second one.
        for (int day : new int[]{2, 9, 16}) {
            hourly.add(bucket(day, 8, "70"));
            hourly.add(bucket(day, 9, day == 16 ? "96" : "90"));
            hourly.add(bucket(day, 14, "40"));
        }

        var result = analyzer.analyze(hourly);

        assertThat(result.sufficientData()).isTrue();
        assertThat(result.daysWithData()).isEqualTo(3);
        HourlySlot top = result.peaks().getFirst();
        assertThat(top.dayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(top.hour()).isEqualTo(9);
        assertThat(top.averageOccupancyPct()).isEqualByComparingTo("92.00");
        assertThat(top.daysWithData()).isEqualTo(3);
        assertThat(result.peaks()).extracting(HourlySlot::hour).containsExactly(9, 8, 14);
        assertThat(result.profile()).extracting(HourlySlot::hour).containsExactly(8, 9, 14);
    }

    @Test
    void reportsInsufficientDataWithFewerThanThreeDays() {
        var result = analyzer.analyze(List.of(bucket(2, 9, "90"), bucket(3, 9, "80")));

        assertThat(result.sufficientData()).isFalse();
        assertThat(result.daysWithData()).isEqualTo(2);
        assertThat(result.peaks()).isEmpty();
        assertThat(result.profile()).isEmpty();
    }

    @Test
    void periodMustStartBeforeItEndsAndStayWithinTheLimit() {
        Instant from = Instant.parse("2026-11-01T00:00:00Z");

        assertThatThrownBy(() -> new AnalysisPeriod(from, from))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("from must be before to.");
        assertThatThrownBy(() -> new AnalysisPeriod(from, from.plus(AnalysisPeriod.MAX_LENGTH).plusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(new AnalysisPeriod(from, from.plus(AnalysisPeriod.MAX_LENGTH)).to())
                .isEqualTo(from.plus(AnalysisPeriod.MAX_LENGTH));
    }

    private static OccupancyBucket bucket(int dayOfNovember, int hour, String pct) {
        return new OccupancyBucket(LocalDateTime.of(2026, 11, dayOfNovember, hour, 0),
                new BigDecimal(pct), new BigDecimal(pct), 60);
    }
}
