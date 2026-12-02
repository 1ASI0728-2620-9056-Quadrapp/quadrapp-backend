package com.upc.quadrapp.notifications.domain.model.valueobjects;

/** Kinds of alert a user can receive; each one is switched on or off in the preferences (US24). */
public enum AlertType {
    /** Saturation forecast inside a subscribed time slot (US23, scenario 1). */
    SATURATION,
    /** Arrival advice of category LOW just issued to the user (US23, scenario 2). */
    LOW_ARRIVAL,
    /** Campus event that affects a subscribed parking lot (US35). */
    CAMPUS_EVENT
}
