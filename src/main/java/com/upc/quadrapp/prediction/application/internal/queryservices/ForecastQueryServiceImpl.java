package com.upc.quadrapp.prediction.application.internal.queryservices;

import com.upc.quadrapp.iam.interfaces.acl.IamContextFacade;
import com.upc.quadrapp.occupancy.interfaces.acl.OccupancyContextFacade;
import com.upc.quadrapp.parkingconfiguration.interfaces.acl.ParkingConfigurationContextFacade;
import com.upc.quadrapp.prediction.application.internal.outboundservices.events.PredictionEventPublisherPort;
import com.upc.quadrapp.prediction.application.internal.outboundservices.persistence.ForecastPersistencePort;
import com.upc.quadrapp.prediction.domain.model.aggregates.Forecast;
import com.upc.quadrapp.prediction.domain.model.events.LowArrivalAdviceIssued;
import com.upc.quadrapp.prediction.domain.model.exceptions.PredictionNotFoundException;
import com.upc.quadrapp.prediction.domain.model.valueobjects.ArrivalAdvice;
import com.upc.quadrapp.prediction.domain.model.valueobjects.ArrivalCategory;
import com.upc.quadrapp.prediction.domain.model.valueobjects.ModelAccuracy;
import com.upc.quadrapp.prediction.domain.model.valueobjects.NextAvailability;
import com.upc.quadrapp.prediction.domain.model.valueobjects.ForecastAccuracyMetrics;
import com.upc.quadrapp.prediction.domain.services.ArrivalAdvisor;
import com.upc.quadrapp.prediction.domain.services.ForecastQueryService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class ForecastQueryServiceImpl implements ForecastQueryService {

    private final ForecastPersistencePort forecasts;
    private final ParkingConfigurationContextFacade parkingConfiguration;
    private final OccupancyContextFacade occupancy;
    private final IamContextFacade iam;
    private final ArrivalAdvisor advisor;
    private final PredictionEventPublisherPort events;
    private final Clock clock;

    public ForecastQueryServiceImpl(
            ForecastPersistencePort forecasts,
            ParkingConfigurationContextFacade parkingConfiguration,
            OccupancyContextFacade occupancy,
            IamContextFacade iam,
            ArrivalAdvisor advisor,
            PredictionEventPublisherPort events,
            @Qualifier("parkingSensingClock") Clock clock
    ) {
        this.forecasts = forecasts;
        this.parkingConfiguration = parkingConfiguration;
        this.occupancy = occupancy;
        this.iam = iam;
        this.advisor = advisor;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public List<Forecast> findLatestByParkingLot(Long parkingLotId) {
        validateParkingLotAccess(parkingLotId);
        return forecasts.findLatestByParkingLot(parkingLotId);
    }

    @Override
    public ForecastAccuracyMetrics accuracyMetricsByParkingLot(Long parkingLotId) {
        validateParkingLotAccess(parkingLotId);
        return forecasts.accuracyMetricsByParkingLot(parkingLotId);
    }

    @Override
    public List<ModelAccuracy> accuracyByModelVersion(Long parkingLotId, Instant from, Instant to,
                                                      int accuracyMarginPct) {
        return forecasts.accuracyByModelVersion(parkingLotId, from, to, accuracyMarginPct);
    }

    /**
     * Transactional only so the LOW advice event goes through the event publication registry:
     * Notifications receives it after the commit (US23, scenario 2). Nothing else is stored.
     */
    @Override
    @Transactional
    public ArrivalAdvice adviseArrival(Long parkingLotId, int etaMinutes) {
        if (etaMinutes < 0 || etaMinutes > ArrivalAdvisor.MAX_ETA_MINUTES) {
            throw new IllegalArgumentException("etaMinutes must be between 0 and 120.");
        }
        // A lot of another institution reads as missing (same check as Parking Configuration).
        var lot = parkingConfiguration.findReadableParkingLot(parkingLotId)
                .orElseThrow(() -> new PredictionNotFoundException("Parking lot not found."));
        Instant now = clock.instant();
        var configuration = parkingConfiguration.findPredictionConfiguration(
                        lot.institutionId(), parkingLotId, now, now.plus(Duration.ofMinutes(60)))
                .orElseThrow(() -> new PredictionNotFoundException("Parking lot not found."));
        ArrivalAdvice advice = advisor.advise(
                        etaMinutes,
                        forecasts.findLatestByParkingLot(parkingLotId),
                        configuration.saturationThresholdPct(),
                        now
                )
                .orElseThrow(() -> new PredictionNotFoundException("Arrival advice not available."));
        if (advice.category() == ArrivalCategory.LOW) {
            events.publish(new LowArrivalAdviceIssued(
                    lot.institutionId(),
                    iam.getCurrentUser().userId(),
                    parkingLotId,
                    advice.etaMinutes(),
                    advice.probabilityOfSpace(),
                    advice.generatedAt()
            ));
        }
        return advice;
    }

    @Override
    public NextAvailability nextAvailability(Long parkingLotId) {
        // A lot of another institution reads as missing (same check as Parking Configuration).
        var lot = parkingConfiguration.findReadableParkingLot(parkingLotId)
                .orElseThrow(() -> new PredictionNotFoundException("Parking lot not found."));
        Instant now = clock.instant();
        int windowMinutes = parkingConfiguration.findPredictionConfiguration(
                        lot.institutionId(), parkingLotId, now, now.plus(Duration.ofMinutes(60)))
                .orElseThrow(() -> new PredictionNotFoundException("Parking lot not found."))
                .flowWindowMinutes();
        long freeSpaces = occupancy.currentOccupancyForInternalUse(parkingLotId).freeCount();
        // A lot without flow counting has no exits to estimate from.
        long exits = occupancy.flowSince(parkingLotId, now.minus(Duration.ofMinutes(windowMinutes)))
                .map(OccupancyContextFacade.FlowView::exits)
                .orElse(0L);
        return advisor.estimateNextAvailability(freeSpaces, exits, windowMinutes);
    }

    private void validateParkingLotAccess(Long parkingLotId) {
        Long institutionId = iam.getCurrentUser().institutionId();
        if (parkingConfiguration.findParkingLot(institutionId, parkingLotId).isEmpty()) {
            throw new PredictionNotFoundException("Parking lot not found.");
        }
    }
}
