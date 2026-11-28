package com.upc.quadrapp.notifications.domain.model.aggregates;

import com.upc.quadrapp.notifications.domain.model.valueobjects.DevicePlatform;

import java.time.Instant;
import java.util.Objects;

/**
 * A push token of a device where a user receives alerts (US33, scenario 2). One token belongs
 * to one user: when another user signs in on the same phone, the token moves to that user.
 */
public class DeviceToken {

    public static final int MAX_LENGTH = 512;

    private final Long id;
    private final String token;
    private Long userId;
    private DevicePlatform platform;
    private boolean valid;
    private Instant registeredAt;
    private Instant invalidatedAt;

    public DeviceToken(Long id, String token, Long userId, DevicePlatform platform, boolean valid,
                       Instant registeredAt, Instant invalidatedAt) {
        if (token == null || token.isBlank() || token.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("token is required and must not exceed " + MAX_LENGTH + " characters.");
        }
        this.id = id;
        this.token = token;
        this.userId = Objects.requireNonNull(userId, "User ID is required.");
        this.platform = Objects.requireNonNull(platform, "platform is required.");
        this.valid = valid;
        this.registeredAt = Objects.requireNonNull(registeredAt, "Registration time is required.");
        this.invalidatedAt = invalidatedAt;
    }

    public static DeviceToken register(String token, Long userId, DevicePlatform platform, Instant now) {
        return new DeviceToken(null, token, userId, platform, true, now, null);
    }

    /** Registering a known token again assigns it to the current user and makes it valid again. */
    public void reassign(Long userId, DevicePlatform platform, Instant now) {
        this.userId = Objects.requireNonNull(userId, "User ID is required.");
        this.platform = Objects.requireNonNull(platform, "platform is required.");
        this.valid = true;
        this.registeredAt = now;
        this.invalidatedAt = null;
    }

    /** The provider rejected the token: no alert is sent to it again (TS12, scenario 3). */
    public void invalidate(Instant now) {
        this.valid = false;
        this.invalidatedAt = now;
    }

    public Long getId() { return id; }
    public String getToken() { return token; }
    public Long getUserId() { return userId; }
    public DevicePlatform getPlatform() { return platform; }
    public boolean isValid() { return valid; }
    public Instant getRegisteredAt() { return registeredAt; }
    public Instant getInvalidatedAt() { return invalidatedAt; }
}
