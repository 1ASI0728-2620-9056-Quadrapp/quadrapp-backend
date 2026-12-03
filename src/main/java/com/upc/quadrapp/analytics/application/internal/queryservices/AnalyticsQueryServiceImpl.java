package com.upc.quadrapp.analytics.application.internal.queryservices;

import com.upc.quadrapp.analytics.application.internal.outboundservices.acl.OccupancyHistoryPort;
import com.upc.quadrapp.analytics.application.internal.outboundservices.acl.ParkingLotAccessPort;
import com.upc.quadrapp.analytics.application.internal.outboundservices.acl.PredictionAccuracyPort;
import com.upc.quadrapp.analytics.domain.model.exceptions.AnalyticsNotFoundException;
import com.upc.quadrapp.analytics.domain.model.queries.GetDemandPatternsQuery;
import com.upc.quadrapp.analytics.domain.model.queries.GetOccupancyHistoryQuery;
import com.upc.quadrapp.analytics.domain.model.queries.GetPeakHoursQuery;
import com.upc.quadrapp.analytics.domain.model.queries.GetPredictionAccuracyQuery;
import com.upc.quadrapp.analytics.domain.model.valueobjects.AccuracyReport;
import com.upc.quadrapp.analytics.domain.model.valueobjects.DemandPatterns;
import com.upc.quadrapp.analytics.domain.model.valueobjects.Granularity;
import com.upc.quadrapp.analytics.domain.model.valueobjects.OccupancyHistory;
import com.upc.quadrapp.analytics.domain.model.valueobjects.PeakAnalysis;
import com.upc.quadrapp.analytics.domain.services.AnalyticsQueryService;
import com.upc.quadrapp.analytics.domain.services.PeakHoursAnalyzer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.ZoneId;

/**
 * Analyses computed on request from the history Occupancy and Prediction already keep
 * (Conformist): Analytics stores nothing of its own. Only the parking staff of the institution
 * may read them (drivers get 403), and a parking lot or zone of another institution reads as
 * missing (404).
 */
@Service
public class AnalyticsQueryServiceImpl implements AnalyticsQueryService {

    private final ParkingLotAccessPort parkingLots;
    private final OccupancyHistoryPort occupancy;
    private final PredictionAccuracyPort prediction;
    private final PeakHoursAnalyzer peakHours;
    private final ZoneId timeZone;

    public AnalyticsQueryServiceImpl(
            ParkingLotAccessPort parkingLots,
            OccupancyHistoryPort occupancy,
            PredictionAccuracyPort prediction,
            @Value("${quadrapp.analytics.time-zone:${quadrapp.prediction.time-zone:America/Lima}}") ZoneId timeZone
    ) {
        this.parkingLots = parkingLots;
        this.occupancy = occupancy;
        this.prediction = prediction;
        this.peakHours = new PeakHoursAnalyzer();
        this.timeZone = timeZone;
    }

    @Override
    public OccupancyHistory handle(GetOccupancyHistoryQuery query) {
        requireReadableLot(query.parkingLotId());
        requireZoneOfLot(query.parkingLotId(), query.zoneId());
        var buckets = occupancy.occupancy(query.parkingLotId(), query.zoneId(), query.period(),
                query.granularity(), timeZone);
        return new OccupancyHistory(query.parkingLotId(), query.zoneId(), query.period(),
                query.granularity(), timeZone, buckets);
    }

    @Override
    public PeakAnalysis handle(GetPeakHoursQuery query) {
        requireReadableLot(query.parkingLotId());
        var hourly = occupancy.occupancy(query.parkingLotId(), null, query.period(), Granularity.HOUR, timeZone);
        var result = peakHours.analyze(hourly);
        return new PeakAnalysis(query.parkingLotId(), query.period(), timeZone, result.sufficientData(),
                result.daysWithData(), result.peaks(), result.profile());
    }

    @Override
    public DemandPatterns handle(GetDemandPatternsQuery query) {
        requireReadableLot(query.parkingLotId());
        requireZoneOfLot(query.parkingLotId(), query.zoneId());
        var hourly = occupancy.occupancy(query.parkingLotId(), query.zoneId(), query.period(), Granularity.HOUR,
                timeZone);
        return new DemandPatterns(query.parkingLotId(), query.zoneId(), query.period(), timeZone,
                peakHours.daysWithData(hourly), peakHours.profile(hourly));
    }

    @Override
    public AccuracyReport handle(GetPredictionAccuracyQuery query) {
        Long institutionId = requireReadableLot(query.parkingLotId());
        int margin = parkingLots.accuracyMarginPct(institutionId, query.parkingLotId());
        return new AccuracyReport(query.parkingLotId(), query.period(), margin,
                prediction.accuracy(query.parkingLotId(), query.period(), margin));
    }

    private void requireZoneOfLot(Long parkingLotId, Long zoneId) {
        if (zoneId != null && !parkingLots.readableParkingLotOfZone(zoneId)
                .map(parkingLotId::equals)
                .orElse(false)) {
            throw new AnalyticsNotFoundException("Zone not found in this parking lot.");
        }
    }

    private Long requireReadableLot(Long parkingLotId) {
        if (!parkingLots.currentUserIsStaff()) {
            throw new AccessDeniedException("Analytics is only available to the parking staff.");
        }
        return parkingLots.readableParkingLotInstitution(parkingLotId)
                .orElseThrow(() -> new AnalyticsNotFoundException("Parking lot not found."));
    }
}
