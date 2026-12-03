package com.upc.quadrapp.prediction.infrastructure.events;

import com.upc.quadrapp.prediction.application.internal.outboundservices.events.PredictionEventPublisherPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Publishes Prediction's domain events as Spring application events. Inside a transaction, the
 * event publication registry stores them for every {@code @ApplicationModuleListener}, which
 * receives them after the commit.
 */
@Component
public class PredictionEventPublisherAdapter implements PredictionEventPublisherPort {

    private final ApplicationEventPublisher events;

    public PredictionEventPublisherAdapter(ApplicationEventPublisher events) {
        this.events = events;
    }

    @Override
    public void publish(Object domainEvent) {
        events.publishEvent(domainEvent);
    }
}
