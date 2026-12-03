package com.upc.quadrapp.notifications.domain.model.exceptions;

/** An active subscription with the same parking lot, days and time range exists (answered with 409). */
public class DuplicateAlertSubscriptionException extends RuntimeException {

    public DuplicateAlertSubscriptionException() {
        super("An active subscription with the same parking lot, days and time slot already exists.");
    }
}
