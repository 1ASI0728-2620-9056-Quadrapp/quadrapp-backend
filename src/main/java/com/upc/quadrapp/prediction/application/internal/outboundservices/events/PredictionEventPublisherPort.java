package com.upc.quadrapp.prediction.application.internal.outboundservices.events;

/** Publishes Prediction's domain events; inside a transaction they are delivered after the commit. */
public interface PredictionEventPublisherPort {

    void publish(Object domainEvent);
}
