package com.upc.quadrapp.notifications.domain.model.commands;

import com.upc.quadrapp.notifications.domain.model.valueobjects.WeeklyTimeSlot;

public record CreateAlertSubscriptionCommand(Long parkingLotId, WeeklyTimeSlot slot) {}
