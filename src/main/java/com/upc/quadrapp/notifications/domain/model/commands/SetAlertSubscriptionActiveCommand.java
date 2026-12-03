package com.upc.quadrapp.notifications.domain.model.commands;

public record SetAlertSubscriptionActiveCommand(Long subscriptionId, boolean active) {}
