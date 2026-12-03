package com.upc.quadrapp.analytics.interfaces.rest;

import com.upc.quadrapp.analytics.domain.model.queries.GetDemandPatternsQuery;
import com.upc.quadrapp.analytics.domain.model.queries.GetOccupancyHistoryQuery;
import com.upc.quadrapp.analytics.domain.model.queries.GetPeakHoursQuery;
import com.upc.quadrapp.analytics.domain.model.queries.GetPredictionAccuracyQuery;
import com.upc.quadrapp.analytics.domain.model.valueobjects.AnalysisPeriod;
import com.upc.quadrapp.analytics.domain.model.valueobjects.Granularity;
import com.upc.quadrapp.analytics.domain.services.AnalyticsQueryService;
import com.upc.quadrapp.analytics.domain.services.AnalyticsReportCommandService;
import com.upc.quadrapp.analytics.interfaces.rest.resources.AccuracyReportResource;
import com.upc.quadrapp.analytics.interfaces.rest.resources.DemandPatternsResource;
import com.upc.quadrapp.analytics.interfaces.rest.resources.ExportReportResource;
import com.upc.quadrapp.analytics.interfaces.rest.resources.OccupancyHistoryResource;
import com.upc.quadrapp.analytics.interfaces.rest.resources.PeakAnalysisResource;
import com.upc.quadrapp.analytics.interfaces.rest.resources.ReportDeliveryResource;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping(value = "/api/v1/analytics", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Analytics", description = "Occupancy history, peak hours, demand patterns, prediction accuracy and "
        + "report exports")
public class AnalyticsController {

    private final AnalyticsQueryService analytics;
    private final AnalyticsReportCommandService reports;

    public AnalyticsController(AnalyticsQueryService analytics, AnalyticsReportCommandService reports) {
        this.analytics = analytics;
        this.reports = reports;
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
            @RequestParam Long parkingLotId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) Long zoneId,
            @RequestParam(defaultValue = "HOUR") Granularity granularity
    ) {
        var query = new GetOccupancyHistoryQuery(parkingLotId, zoneId, new AnalysisPeriod(from, to), granularity);
        return ResponseEntity.ok(OccupancyHistoryResource.from(analytics.handle(query)));
    }

    @Operation(
            operationId = "getPeakHours",
            summary = "Get the peak hours of a parking lot",
            description = "ADMIN and OPERATOR of the institution. The busiest weekday-hour slots of the period and "
                    + "the full weekday-hour profile to compare them (US22). sufficientData is false, with empty "
                    + "lists, when fewer than 3 days have data. Same 400 and 404 rules as the occupancy history."
    )
    @GetMapping("/peak-hours")
    public ResponseEntity<PeakAnalysisResource> peakHours(
            @RequestParam Long parkingLotId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to
    ) {
        var query = new GetPeakHoursQuery(parkingLotId, new AnalysisPeriod(from, to));
        return ResponseEntity.ok(PeakAnalysisResource.from(analytics.handle(query)));
    }

    @Operation(
            operationId = "getDemandPatterns",
            summary = "Get the demand patterns of a parking lot",
            description = "ADMIN and OPERATOR of the institution. Average occupancy (occupied / known spaces) per "
                    + "weekday and local hour of the analytics time zone over the period, for the whole parking lot "
                    + "or one zone, with the days each slot had data; patterns is empty when the period has no "
                    + "record. Same 400, 403 and 404 rules as the occupancy history."
    )
    @GetMapping("/demand-patterns")
    public ResponseEntity<DemandPatternsResource> demandPatterns(
            @RequestParam Long parkingLotId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) Long zoneId
    ) {
        var query = new GetDemandPatternsQuery(parkingLotId, zoneId, new AnalysisPeriod(from, to));
        return ResponseEntity.ok(DemandPatternsResource.from(analytics.handle(query)));
    }

    @Operation(
            operationId = "getPredictionAccuracy",
            summary = "Get the prediction accuracy of a parking lot",
            description = "ADMIN and OPERATOR of the institution. Mean absolute error (percentage points) and share "
                    + "of forecasts within the parking lot's accuracy margin, per model version and horizon, for "
                    + "the forecasts whose target time falls in the period (US34, TS11). computable is false when "
                    + "no forecast of the period could be compared. Forecasts are kept 7 days."
    )
    @GetMapping("/prediction-accuracy")
    public ResponseEntity<AccuracyReportResource> predictionAccuracy(
            @RequestParam Long parkingLotId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to
    ) {
        var query = new GetPredictionAccuracyQuery(parkingLotId, new AnalysisPeriod(from, to));
        return ResponseEntity.ok(AccuracyReportResource.from(analytics.handle(query)));
    }

    @Operation(
            operationId = "exportAnalyticsReport",
            summary = "Export an analytics report by email",
            description = "ADMIN and OPERATOR of the institution (403 for drivers, 404 for a parking lot of "
                    + "another institution). Body {parkingLotId, from, to, sections, format}: from and to are "
                    + "ISO-8601 instants, sections is a non-empty list of OCCUPANCY (hourly occupancy history), "
                    + "ACCURACY (prediction accuracy) and ALERTS (no alert history is available yet, so the block "
                    + "says so), and format is CSV or PDF. Answers 202 with the requester's masked email (for "
                    + "example p***@upc.edu.pe) and emails a CSV attachment with one block per requested section. "
                    + "PDF answers 422 because only CSV is available; an invalid body, empty sections, from not "
                    + "before to or a period over 93 days answer 400.",
            responses = @ApiResponse(
                    responseCode = "202",
                    description = "Report accepted; it is emailed to the requester",
                    content = @Content(schema = @Schema(implementation = ReportDeliveryResource.class))
            )
    )
    @PostMapping(value = "/reports", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReportDeliveryResource> exportReport(@RequestBody ExportReportResource resource) {
        String sentTo = reports.handle(resource.toCommand());
        return ResponseEntity.accepted().body(ReportDeliveryResource.from(sentTo));
    }
}
