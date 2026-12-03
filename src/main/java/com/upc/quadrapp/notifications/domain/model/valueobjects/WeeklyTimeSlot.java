package com.upc.quadrapp.notifications.domain.model.valueobjects;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Days of the week and a local time range {@code [from, to)} in which a driver usually arrives
 * (US33). The range never crosses midnight: {@code to} must be after {@code from}.
 */
public record WeeklyTimeSlot(Set<DayOfWeek> days, LocalTime from, LocalTime to) {

    public WeeklyTimeSlot {
        if (days == null || days.isEmpty()) {
            throw new InvalidAlertSubscriptionException("days", "At least one day is required.");
        }
        if (from == null) {
            throw new InvalidAlertSubscriptionException("from", "from is required (HH:mm).");
        }
        if (to == null) {
            throw new InvalidAlertSubscriptionException("to", "to is required (HH:mm).");
        }
        if (!to.isAfter(from)) {
            throw new InvalidAlertSubscriptionException("to", "to must be after from; the slot cannot cross midnight.");
        }
        days = Collections.unmodifiableSet(EnumSet.copyOf(days));
    }

    /** Whether the local moment falls inside the slot. */
    public boolean covers(LocalDateTime moment) {
        LocalTime time = moment.toLocalTime();
        return days.contains(moment.getDayOfWeek()) && !time.isBefore(from) && time.isBefore(to);
    }

    /** Whether the local interval {@code [start, end)} shares any minute with the slot (at most 31 days are checked). */
    public boolean overlaps(LocalDateTime start, LocalDateTime end) {
        LocalDate lastDay = end.toLocalDate();
        LocalDate day = start.toLocalDate();
        for (int checked = 0; !day.isAfter(lastDay) && checked < 31; checked++, day = day.plusDays(1)) {
            if (!days.contains(day.getDayOfWeek())) {
                continue;
            }
            LocalDateTime slotStart = day.atTime(from);
            LocalDateTime slotEnd = day.atTime(to);
            if (slotStart.isBefore(end) && start.isBefore(slotEnd)) {
                return true;
            }
        }
        return false;
    }
}
