package com.upc.quadrapp.notifications.domain.model.valueobjects;

/**
 * Alerts for the parking staff (operators and administrators) that an administrator switches on
 * or off per parking lot with a notification rule (US40). Driver alerts are configured by each
 * driver in the preferences instead.
 */
public enum StaffAlertType {
    /** Few free spaces left in the parking lot. */
    LIMITED_AVAILABILITY,
    /** Spaces without data because sensors stopped reporting. */
    STALE_DATA
}
