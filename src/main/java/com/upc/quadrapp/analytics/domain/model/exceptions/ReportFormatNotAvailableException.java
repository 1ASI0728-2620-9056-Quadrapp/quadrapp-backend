package com.upc.quadrapp.analytics.domain.model.exceptions;

/** The requested report format cannot be produced yet (answered with 422). */
public class ReportFormatNotAvailableException extends RuntimeException {

    public ReportFormatNotAvailableException(String message) {
        super(message);
    }
}
