package com.upc.quadrapp.parkingconfiguration.domain.model.exceptions;

/**
 * The layout was published from a version that is no longer the current one, so the publication
 * was rejected and nothing changed (HTTP 409).
 */
public class LayoutVersionConflictException extends RuntimeException {

    public LayoutVersionConflictException(int baseVersion) {
        super("The layout changed: version " + baseVersion + " is no longer the current version.");
    }
}
