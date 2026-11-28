package com.upc.quadrapp.parkingsensing.infrastructure.readings.http;

/** The gateway is unknown, decommissioned, or presented a wrong key. */
public class GatewayAuthenticationException extends RuntimeException {
    public GatewayAuthenticationException() {
        super("Unknown gateway or wrong key.");
    }
}
