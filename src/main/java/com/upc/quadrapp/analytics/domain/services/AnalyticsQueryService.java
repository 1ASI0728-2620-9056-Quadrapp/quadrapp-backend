package com.upc.quadrapp.analytics.domain.services;

import com.upc.quadrapp.analytics.domain.model.queries.GetDemandPatternsQuery;
import com.upc.quadrapp.analytics.domain.model.queries.GetOccupancyHistoryQuery;
import com.upc.quadrapp.analytics.domain.model.queries.GetPeakHoursQuery;
import com.upc.quadrapp.analytics.domain.model.queries.GetPredictionAccuracyQuery;
import com.upc.quadrapp.analytics.domain.model.valueobjects.AccuracyReport;
import com.upc.quadrapp.analytics.domain.model.valueobjects.DemandPatterns;
import com.upc.quadrapp.analytics.domain.model.valueobjects.OccupancyHistory;
import com.upc.quadrapp.analytics.domain.model.valueobjects.PeakAnalysis;

/** Read-only analyses for the parking staff of an institution (roles ADMIN and OPERATOR). */
public interface AnalyticsQueryService {

    OccupancyHistory handle(GetOccupancyHistoryQuery query);

    PeakAnalysis handle(GetPeakHoursQuery query);

    DemandPatterns handle(GetDemandPatternsQuery query);

    AccuracyReport handle(GetPredictionAccuracyQuery query);
}
