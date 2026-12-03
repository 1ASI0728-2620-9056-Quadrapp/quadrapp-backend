package com.upc.quadrapp.parkingconfiguration.domain.model.exceptions;

/** The layout cannot be published as it is, for example because it has no spaces (HTTP 422). */
public class LayoutNotPublishableException extends RuntimeException {

    public LayoutNotPublishableException(String message) {
        super(message);
    }
}
