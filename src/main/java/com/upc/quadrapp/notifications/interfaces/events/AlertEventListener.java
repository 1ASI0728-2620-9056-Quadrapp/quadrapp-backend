package com.upc.quadrapp.notifications.interfaces.events;

import com.upc.quadrapp.notifications.domain.services.AlertDispatchService;
import com.upc.quadrapp.parkingconfiguration.domain.model.events.CampusEventProvided;
import com.upc.quadrapp.prediction.domain.model.events.LowArrivalAdviceIssued;
import com.upc.quadrapp.prediction.domain.model.events.SaturationForecasted;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Consumer of the Published Language of Prediction and Parking Configuration. Each event arrives
 * after the publisher's transaction commits, in a new transaction; a delivery that fails is
 * retried by the event publication registry, and the delivery log stops any repeated alert.
 */
@Component
public class AlertEventListener {

    private final AlertDispatchService dispatch;

    public AlertEventListener(AlertDispatchService dispatch) {
        this.dispatch = dispatch;
    }

    @ApplicationModuleListener
    public void on(SaturationForecasted event) {
        dispatch.onSaturationForecasted(event.tenantId(), event.parkingLotId(), event.saturationExpectedAt(),
                event.expectedOccupancyPct());
    }

    @ApplicationModuleListener
    public void on(LowArrivalAdviceIssued event) {
        dispatch.onLowArrivalAdvice(event.userId(), event.parkingLotId(), event.etaMinutes(),
                event.probabilityOfSpace(), event.generatedAt());
    }

    @ApplicationModuleListener
    public void on(CampusEventProvided event) {
        dispatch.onCampusEvent(event.campusEventId(), event.tenantId(), event.parkingLotId(), event.startAt(),
                event.endAt(), event.impact());
    }
}
