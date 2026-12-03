package com.upc.quadrapp.notifications.domain.model.valueobjects;

import com.upc.quadrapp.notifications.domain.model.aggregates.NotificationPreferences;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WeeklyTimeSlotTest {

    // Mondays and Wednesdays from 07:00 to 09:00.
    private final WeeklyTimeSlot slot = new WeeklyTimeSlot(
            Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), LocalTime.of(7, 0), LocalTime.of(9, 0));

    @Test
    void coversOnlyItsDaysAndTheHalfOpenTimeRange() {
        assertThat(slot.covers(LocalDateTime.of(2026, 11, 23, 7, 0))).isTrue();   // Monday 07:00
        assertThat(slot.covers(LocalDateTime.of(2026, 11, 25, 8, 59))).isTrue();  // Wednesday 08:59
        assertThat(slot.covers(LocalDateTime.of(2026, 11, 23, 9, 0))).isFalse();  // end is excluded
        assertThat(slot.covers(LocalDateTime.of(2026, 11, 24, 8, 0))).isFalse();  // Tuesday
    }

    @Test
    void overlapsAnIntervalThatSharesAMinuteOnOneOfItsDays() {
        // Monday 08:30-10:00 shares 08:30-09:00.
        assertThat(slot.overlaps(LocalDateTime.of(2026, 11, 23, 8, 30), LocalDateTime.of(2026, 11, 23, 10, 0))).isTrue();
        // Monday 09:00-12:00 starts when the slot ends.
        assertThat(slot.overlaps(LocalDateTime.of(2026, 11, 23, 9, 0), LocalDateTime.of(2026, 11, 23, 12, 0))).isFalse();
        // Tuesday all day, then Wednesday until 07:30.
        assertThat(slot.overlaps(LocalDateTime.of(2026, 11, 24, 0, 0), LocalDateTime.of(2026, 11, 25, 7, 30))).isTrue();
    }

    @Test
    void rejectsAnEmptyDaySetAndASlotThatCrossesMidnight() {
        assertThatThrownBy(() -> new WeeklyTimeSlot(Set.of(), LocalTime.of(7, 0), LocalTime.of(9, 0)))
                .isInstanceOf(InvalidAlertSubscriptionException.class)
                .extracting("field").isEqualTo("days");
        assertThatThrownBy(() -> new WeeklyTimeSlot(Set.of(DayOfWeek.FRIDAY), LocalTime.of(22, 0), LocalTime.of(1, 0)))
                .isInstanceOf(InvalidAlertSubscriptionException.class)
                .extracting("field").isEqualTo("to");
    }

    @Test
    void preferencesSwitchEveryAlertOffWithPushDisabled() {
        var defaults = NotificationPreferences.defaults(7L, NotificationLocale.ES_419);
        assertThat(defaults.allows(AlertType.SATURATION)).isTrue();
        assertThat(defaults.allows(AlertType.CAMPUS_EVENT)).isFalse();

        var silenced = new NotificationPreferences(7L, false, true, true, true, true, NotificationLocale.EN_US);
        assertThat(silenced.allows(AlertType.SATURATION)).isFalse();
        assertThat(silenced.allows(AlertType.LOW_ARRIVAL)).isFalse();
    }
}
