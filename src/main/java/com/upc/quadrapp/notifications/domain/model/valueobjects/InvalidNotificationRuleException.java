package com.upc.quadrapp.notifications.domain.model.valueobjects;

/** A field of a notification rule breaks a rule (answered with 400 naming the field). */
public class InvalidNotificationRuleException extends IllegalArgumentException {

    private final String field;

    public InvalidNotificationRuleException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String field() {
        return field;
    }
}
