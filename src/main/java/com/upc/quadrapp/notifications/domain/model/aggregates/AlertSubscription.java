package com.upc.quadrapp.notifications.domain.model.aggregates;

import com.upc.quadrapp.notifications.domain.model.valueobjects.WeeklyTimeSlot;

import java.time.Instant;
import java.util.Objects;

/**
 * A driver's subscription to the alerts of a parking lot in a weekly time slot (US33). An
 * inactive subscription is kept so it can be switched on again; deleting it is permanent.
 */
public class AlertSubscription {

    private final Long id;
    private final Long userId;
    private final Long institutionId;
    private final Long parkingLotId;
    private final WeeklyTimeSlot slot;
    private boolean active;
    private final Instant createdAt;
    private Instant updatedAt;

    public AlertSubscription(Long id, Long userId, Long institutionId, Long parkingLotId, WeeklyTimeSlot slot,
                             boolean active, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.userId = Objects.requireNonNull(userId, "User ID is required.");
        this.institutionId = Objects.requireNonNull(institutionId, "Institution ID is required.");
        this.parkingLotId = Objects.requireNonNull(parkingLotId, "Parking lot ID is required.");
        this.slot = Objects.requireNonNull(slot, "The time slot is required.");
        this.active = active;
        this.createdAt = Objects.requireNonNull(createdAt, "Creation time is required.");
        this.updatedAt = Objects.requireNonNull(updatedAt, "Update time is required.");
    }

    public static AlertSubscription create(Long userId, Long institutionId, Long parkingLotId,
                                           WeeklyTimeSlot slot, Instant now) {
        return new AlertSubscription(null, userId, institutionId, parkingLotId, slot, true, now, now);
    }

    public void setActive(boolean active, Instant now) {
        this.active = active;
        this.updatedAt = now;
    }

    /** Same parking lot, days and time range: two active ones would send every alert twice. */
    public boolean hasSameSlotAs(AlertSubscription other) {
        return parkingLotId.equals(other.parkingLotId) && slot.equals(other.slot);
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Long getInstitutionId() { return institutionId; }
    public Long getParkingLotId() { return parkingLotId; }
    public WeeklyTimeSlot getSlot() { return slot; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
