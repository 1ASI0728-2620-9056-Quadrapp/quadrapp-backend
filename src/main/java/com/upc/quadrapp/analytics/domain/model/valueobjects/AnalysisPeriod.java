package com.upc.quadrapp.analytics.domain.model.valueobjects;

import java.time.Duration;
import java.time.Instant;

/**
 * The period {@code [from, to)} an analysis covers. The start must be before the end (TS11,
 * scenario 2) and the period cannot exceed {@link #MAX_LENGTH}: the occupancy history is kept
 * 8 weeks, so a longer period only adds empty time.
 */
public record AnalysisPeriod(Instant from, Instant to) {

    public static final Duration MAX_LENGTH = Duration.ofDays(93);

    public AnalysisPeriod {
        if (from == null || to == null) {
            throw new IllegalArgumentException("from and to are required.");
        }
        if (!from.isBefore(to)) {
            throw new IllegalArgumentException("from must be before to.");
        }
        if (Duration.between(from, to).compareTo(MAX_LENGTH) > 0) {
            throw new IllegalArgumentException("The period cannot exceed " + MAX_LENGTH.toDays() + " days.");
        }
    }
}
