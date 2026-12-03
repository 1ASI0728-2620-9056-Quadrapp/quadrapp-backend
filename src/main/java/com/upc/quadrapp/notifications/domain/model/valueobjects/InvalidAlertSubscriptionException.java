package com.upc.quadrapp.notifications.domain.model.valueobjects;

/** A field of an alert subscription breaks a rule (answered with 400 naming the field). */
public class InvalidAlertSubscriptionException extends IllegalArgumentException {

    private final String field;

    public InvalidAlertSubscriptionException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String field() {
        return field;
    }
}
