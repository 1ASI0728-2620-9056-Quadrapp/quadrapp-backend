package com.upc.quadrapp.analytics.interfaces.rest;

import com.upc.quadrapp.analytics.domain.model.queries.GetOccupancyHistoryQuery;
import com.upc.quadrapp.analytics.domain.model.queries.GetPeakHoursQuery;
import com.upc.quadrapp.analytics.domain.model.queries.GetPredictionAccuracyQuery;
import com.upc.quadrapp.analytics.domain.model.valueobjects.AnalysisPeriod;
import com.upc.quadrapp.analytics.domain.model.valueobjects.Granularity;
import com.upc.quadrapp.analytics.domain.services.AnalyticsQueryService;
import com.upc.quadrapp.analytics.interfaces.rest.resources.AccuracyReportResource;
import com.upc.quadrapp.analytics.interfaces.rest.resources.OccupancyHistoryResource;
import com.upc.quadrapp.analytics.interfaces.rest.resources.PeakAnalysisResource;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping(value = "/api/v1/analytics", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Analytics", description = "Occupancy history, peak hours and prediction accuracy")
public class AnalyticsController {

    private final AnalyticsQueryService analytics;

    public AnalyticsController(AnalyticsQueryService analytics) {
        this.analytics = analytics;
    }

    @Operation(
            operationId = "getOccupancyHistory",
            summary = "Get the occupancy history of a parking lot",
            description = "ADMIN and OPERATOR of the institution (403 for drivers). Occupancy aggregated per HOUR "
                    + "(default) or DAY of the analytics time zone, for the whole parking lot or one zone (US21, "
                    + "TS11). from and to are ISO-8601 instants; 400 when from is not before to or the period "
                    + "exceeds 93 days; 404 for a parking lot or zone of another institution. hasData is false "
                    + "when the period has no record."
    )
    @GetMapping("/occupancy")
    public ResponseEntity<OccupancyHistoryResource> occupancy(
            @RequestParam Long lotId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) Long zoneId,
            @RequestParam(defaultValue = "HOUR") Granularity granularity
    ) {
        var query = new GetOccupancyHistoryQuery(lotId, zoneId, new AnalysisPeriod(from, to), granularity);
        return ResponseEntity.ok(OccupancyHistoryResource.from(analytics.handle(query)));
    }

    @Operation(
            operationId = "getPeakHours",
            summary = "Get the peak hours of a parking lot",
            description = "ADMIN and OPERATOR of the institution. The busiest weekday-hour slots of the period and "
                    + "the full weekday-hour profile to compare them (US22). sufficientData is false, with empty "
                    + "lists, when fewer than 3 days have data. Same 400 and 404 rules as the occupancy history."
    )
    @GetMapping("/peaks")
    public ResponseEntity<PeakAnalysisResource> peaks(
            @RequestParam Long lotId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to
    ) {
        var query = new GetPeakHoursQuery(lotId, new AnalysisPeriod(from, to));
        return ResponseEntity.ok(PeakAnalysisResource.from(analytics.handle(query)));
    }

    @Operation(
            operationId = "getPredictionAccuracy",
            summary = "Get the prediction accuracy of a parking lot",
            description = "ADMIN and OPERATOR of the institution. Mean absolute error (percentage points) and share "
                    + "of forecasts within the parking lot's accuracy margin, per model version and horizon, for "
                    + "the forecasts whose target time falls in the period (US34, TS11). computable is false when "
                    + "no forecast of the period could be compared. Forecasts are kept 7 days."
    )
    @GetMapping("/accuracy")
    public ResponseEntity<AccuracyReportResource> accuracy(
            @RequestParam Long lotId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to
    ) {
        var query = new GetPredictionAccuracyQuery(lotId, new AnalysisPeriod(from, to));
        return ResponseEntity.ok(AccuracyReportResource.from(analytics.handle(query)));
    }
}
