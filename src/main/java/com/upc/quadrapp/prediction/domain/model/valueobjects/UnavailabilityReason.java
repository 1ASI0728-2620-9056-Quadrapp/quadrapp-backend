package com.upc.quadrapp.prediction.domain.model.valueobjects;

/** Why no next-availability range is given (US36). */
public enum UnavailabilityReason {
    /** The parking lot has free spaces, so no wait needs to be estimated (scenario 3). */
    HAS_FREE_SPACES,
    /** The parking lot is full and no exit was counted in the flow window (scenario 2). */
    NO_EXITS
}
