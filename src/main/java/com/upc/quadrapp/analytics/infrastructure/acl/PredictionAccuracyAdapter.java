package com.upc.quadrapp.analytics.infrastructure.acl;

import com.upc.quadrapp.analytics.application.internal.outboundservices.acl.PredictionAccuracyPort;
import com.upc.quadrapp.analytics.domain.model.valueobjects.AnalysisPeriod;
import com.upc.quadrapp.analytics.domain.model.valueobjects.ModelAccuracy;
import com.upc.quadrapp.prediction.interfaces.acl.PredictionContextFacade;
import org.springframework.stereotype.Component;

import java.util.List;

/** Anticorruption layer to Prediction: reads the accuracy of its evaluated forecasts. */
@Component
public class PredictionAccuracyAdapter implements PredictionAccuracyPort {

    private final PredictionContextFacade prediction;

    public PredictionAccuracyAdapter(PredictionContextFacade prediction) {
        this.prediction = prediction;
    }

    @Override
    public List<ModelAccuracy> accuracy(Long parkingLotId, AnalysisPeriod period, int accuracyMarginPct) {
        return prediction.accuracyByModelVersion(parkingLotId, period.from(), period.to(), accuracyMarginPct)
                .stream()
                .map(view -> new ModelAccuracy(view.modelVersion(), view.horizonMinutes(),
                        view.evaluatedForecasts(), view.meanAbsoluteErrorPct(), view.withinMarginPct()))
                .toList();
    }
}
