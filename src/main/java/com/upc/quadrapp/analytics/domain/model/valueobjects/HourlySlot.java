package com.upc.quadrapp.analytics.domain.model.valueobjects;

import java.math.BigDecimal;
import java.time.DayOfWeek;

/** Average occupancy of one weekday and hour over the analysed period, with the days it had data. */
public record HourlySlot(
        DayOfWeek dayOfWeek,
        int hour,
        BigDecimal averageOccupancyPct,
        int daysWithData
) {
}
