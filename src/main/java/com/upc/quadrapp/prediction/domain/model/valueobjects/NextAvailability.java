package com.upc.quadrapp.prediction.domain.model.valueobjects;

/**
 * Estimated range of minutes until a space is freed when the parking lot is full, or the reason
 * why there is none (US36). Derived on each request and never stored.
 */
public record NextAvailability(
        boolean available,
        Integer minMinutes,
        Integer maxMinutes,
        UnavailabilityReason reason
) {
    public NextAvailability {
        if (available) {
            if (minMinutes == null || maxMinutes == null || minMinutes < 1 || maxMinutes < minMinutes || reason != null) {
                throw new IllegalArgumentException("An estimate needs 1 <= minMinutes <= maxMinutes and no reason.");
            }
        } else if (reason == null || minMinutes != null || maxMinutes != null) {
            throw new IllegalArgumentException("A missing estimate needs a reason and no range.");
        }
    }

    public static NextAvailability estimated(int minMinutes, int maxMinutes) {
        return new NextAvailability(true, minMinutes, maxMinutes, null);
    }

    public static NextAvailability notNeeded() {
        return new NextAvailability(false, null, null, UnavailabilityReason.HAS_FREE_SPACES);
    }

    public static NextAvailability noExits() {
        return new NextAvailability(false, null, null, UnavailabilityReason.NO_EXITS);
    }

    public boolean isEstimated() {
        return available;
    }
}
