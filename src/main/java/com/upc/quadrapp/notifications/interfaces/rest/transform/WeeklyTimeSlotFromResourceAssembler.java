package com.upc.quadrapp.notifications.interfaces.rest.transform;

import com.upc.quadrapp.notifications.domain.model.valueobjects.InvalidAlertSubscriptionException;
import com.upc.quadrapp.notifications.domain.model.valueobjects.WeeklyTimeSlot;
import com.upc.quadrapp.notifications.interfaces.rest.resources.CreateAlertSubscriptionResource;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.EnumSet;
import java.util.Set;

public final class WeeklyTimeSlotFromResourceAssembler {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private WeeklyTimeSlotFromResourceAssembler() {
    }

    public static WeeklyTimeSlot toValueObject(CreateAlertSubscriptionResource resource) {
        if (resource.days() == null || resource.days().isEmpty()) {
            throw new InvalidAlertSubscriptionException("days", "At least one day is required.");
        }
        Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        for (Integer day : resource.days()) {
            if (day == null || day < 1 || day > 7 || !days.add(DayOfWeek.of(day))) {
                throw new InvalidAlertSubscriptionException("days", "days must be distinct ISO weekdays from 1 to 7.");
            }
        }
        return new WeeklyTimeSlot(days, time(resource.from(), "from"), time(resource.to(), "to"));
    }

    private static LocalTime time(String value, String field) {
        if (value == null) {
            throw new InvalidAlertSubscriptionException(field, field + " is required (HH:mm).");
        }
        try {
            return LocalTime.parse(value, HH_MM);
        } catch (DateTimeParseException invalid) {
            throw new InvalidAlertSubscriptionException(field, field + " must be a time in HH:mm format.");
        }
    }
}
