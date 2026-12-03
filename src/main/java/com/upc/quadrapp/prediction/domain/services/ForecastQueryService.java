package com.upc.quadrapp.prediction.domain.services;

import com.upc.quadrapp.prediction.domain.model.aggregates.Forecast;
import com.upc.quadrapp.prediction.domain.model.valueobjects.ArrivalAdvice;
import com.upc.quadrapp.prediction.domain.model.valueobjects.ForecastAccuracyMetrics;
import com.upc.quadrapp.prediction.domain.model.valueobjects.ModelAccuracy;
import com.upc.quadrapp.prediction.domain.model.valueobjects.NextAvailability;

import java.time.Instant;
import java.util.List;

public interface ForecastQueryService {

    List<Forecast> findLatestByParkingLot(Long parkingLotId);

    ForecastAccuracyMetrics accuracyMetricsByParkingLot(Long parkingLotId);

    /**
     * Accuracy per model version and horizon of the forecasts whose target time falls in
     * {@code [from, to)}. Internal read: the caller checks access to the parking lot.
     */
    List<ModelAccuracy> accuracyByModelVersion(Long parkingLotId, Instant from, Instant to, int accuracyMarginPct);

    /**
     * Arrival advice for a parking lot the user can read, from its latest valid forecasts. Not
     * stored. 404 when the lot is missing or of another institution, or no forecast is valid.
     */
    ArrivalAdvice adviseArrival(Long parkingLotId, int etaMinutes);

    /**
     * Next availability of a parking lot the user can read, from its free spaces and the exits of
     * its flow window. Not stored. 404 when the lot is missing or of another institution.
     */
    NextAvailability nextAvailability(Long parkingLotId);
}
