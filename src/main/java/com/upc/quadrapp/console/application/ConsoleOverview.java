package com.upc.quadrapp.console.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * State of a parking lot during a shift. {@code consolidatedAt} is the last sensor report; the data
 * is stale when none arrived within {@code staleAfterSeconds}. {@code flow} is null when no access
 * counts it and {@code saturation} when none is expected, unless {@code unavailable} lists them.
 */
public record ConsoleOverview(Long lotId, long capacity, long free, long occupied, long unknown, Flow flow,
                              Saturation saturation, Instant consolidatedAt, Instant serverTime,
                              int staleAfterSeconds, boolean stale, List<String> unavailable) {

    public record Flow(long entries, long exits, int windowMin) {}

    public record Saturation(Instant expectedAt, BigDecimal pct) {}
}
