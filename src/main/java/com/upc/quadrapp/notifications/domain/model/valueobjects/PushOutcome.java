package com.upc.quadrapp.notifications.domain.model.valueobjects;

public enum PushOutcome {
    DELIVERED,
    /** The messaging provider rejected the token: it is never used again (TS12, scenario 3). */
    INVALID_TOKEN,
    /** Temporary failure; the token stays valid. */
    FAILED
}
