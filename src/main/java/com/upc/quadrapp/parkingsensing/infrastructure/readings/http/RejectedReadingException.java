package com.upc.quadrapp.parkingsensing.infrastructure.readings.http;

/** The reading can never be processed, so the gateway must not send it again. */
public class RejectedReadingException extends RuntimeException {
    public RejectedReadingException(String message) {
        super(message);
    }
}
