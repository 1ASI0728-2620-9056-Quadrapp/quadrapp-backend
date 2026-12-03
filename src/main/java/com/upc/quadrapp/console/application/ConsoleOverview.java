package com.upc.quadrapp.console.application;

import io.swagger.v3.oas.annotations.media.Schema;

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

    @Schema(description = "Entries and exits of the last windowMin minutes through the accesses that count flow; "
            + "accesses splits them by access (every access that counts flow, zero counts included, ordered by "
            + "accessId) and adds up to the lot totals.")
    public record Flow(long entries, long exits, int windowMin, List<AccessFlow> accesses) {}

    @Schema(description = "Entries and exits of one access in the same window as the lot totals.")
    public record AccessFlow(Long accessId, long entries, long exits) {}

    public record Saturation(Instant expectedAt, BigDecimal pct) {}
}
