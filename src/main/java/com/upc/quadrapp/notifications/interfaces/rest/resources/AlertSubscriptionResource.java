package com.upc.quadrapp.notifications.interfaces.rest.resources;

import com.upc.quadrapp.notifications.domain.model.aggregates.AlertSubscription;

import java.time.DayOfWeek;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** {@code days} are ISO weekdays (1 = Monday ... 7 = Sunday); {@code from} and {@code to} are "HH:mm" in Lima time. */
public record AlertSubscriptionResource(Long id, Long lotId, List<Integer> days, String from, String to, boolean active) {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    public static AlertSubscriptionResource from(AlertSubscription subscription) {
        return new AlertSubscriptionResource(
                subscription.getId(),
                subscription.getParkingLotId(),
                subscription.getSlot().days().stream().map(DayOfWeek::getValue).sorted().toList(),
                HH_MM.format(subscription.getSlot().from()),
                HH_MM.format(subscription.getSlot().to()),
                subscription.isActive()
        );
    }
}
