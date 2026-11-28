package com.upc.quadrapp.notifications.domain.model.valueobjects;

import java.util.Arrays;

/** Language of the alert texts; the API uses these tags (the same ones IAM keeps for the user). */
public enum NotificationLocale {
    EN_US("en-US"),
    ES_419("es-419");

    private final String tag;

    NotificationLocale(String tag) {
        this.tag = tag;
    }

    public String tag() {
        return tag;
    }

    public static NotificationLocale fromTag(String tag) {
        return Arrays.stream(values())
                .filter(locale -> locale.tag.equals(tag))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("locale must be en-US or es-419."));
    }

    /** Any unknown tag falls back to Spanish, the default language of the users. */
    public static NotificationLocale fromTagOrDefault(String tag) {
        return Arrays.stream(values()).filter(locale -> locale.tag.equals(tag)).findFirst().orElse(ES_419);
    }
}
