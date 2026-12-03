package com.upc.quadrapp.analytics.application.internal.outboundservices.acl;

import com.upc.quadrapp.analytics.domain.model.valueobjects.AnalysisPeriod;
import com.upc.quadrapp.analytics.domain.model.valueobjects.ModelAccuracy;

import java.util.List;

/** Accuracy of the evaluated forecasts kept by Prediction. */
public interface PredictionAccuracyPort {

    List<ModelAccuracy> accuracy(Long parkingLotId, AnalysisPeriod period, int accuracyMarginPct);
}
