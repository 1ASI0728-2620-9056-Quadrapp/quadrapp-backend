package com.upc.quadrapp.analytics.domain.model.exceptions;

/** The parking lot or zone does not exist or belongs to another institution (answered with 404). */
public class AnalyticsNotFoundException extends RuntimeException {

    public AnalyticsNotFoundException(String message) {
        super(message);
    }
}
