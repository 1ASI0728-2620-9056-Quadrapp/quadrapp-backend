package com.upc.quadrapp.notifications.domain.model.exceptions;

/** The subscription or parking lot does not exist or is not the user's (answered with 404). */
public class NotificationNotFoundException extends RuntimeException {

    public NotificationNotFoundException(String message) {
        super(message);
    }
}
