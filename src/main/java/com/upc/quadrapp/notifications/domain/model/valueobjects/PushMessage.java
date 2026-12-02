package com.upc.quadrapp.notifications.domain.model.valueobjects;

import java.util.Map;

/** Text of an alert plus the data the app uses to open the right screen ({@code type}, {@code lotId}). */
public record PushMessage(String title, String body, Map<String, String> data) {
    public PushMessage {
        data = Map.copyOf(data);
    }
}
