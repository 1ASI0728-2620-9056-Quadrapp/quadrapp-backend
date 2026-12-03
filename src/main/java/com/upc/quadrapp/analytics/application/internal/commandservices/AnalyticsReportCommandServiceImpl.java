package com.upc.quadrapp.analytics.application.internal.commandservices;

import com.upc.quadrapp.analytics.application.internal.accesscontrol.ParkingStaffAccess;
import com.upc.quadrapp.analytics.application.internal.outboundservices.acl.RequesterEmailPort;
import com.upc.quadrapp.analytics.application.internal.outboundservices.mail.ReportDeliveryService;
import com.upc.quadrapp.analytics.domain.model.commands.ExportAnalyticsReportCommand;
import com.upc.quadrapp.analytics.domain.model.exceptions.ReportFormatNotAvailableException;
import com.upc.quadrapp.analytics.domain.model.queries.GetOccupancyHistoryQuery;
import com.upc.quadrapp.analytics.domain.model.queries.GetPredictionAccuracyQuery;
import com.upc.quadrapp.analytics.domain.model.valueobjects.Granularity;
import com.upc.quadrapp.analytics.domain.model.valueobjects.ReportFormat;
import com.upc.quadrapp.analytics.domain.services.AnalyticsQueryService;
import com.upc.quadrapp.analytics.domain.services.AnalyticsReportCommandService;
import org.springframework.stereotype.Service;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * Builds the report from the same analyses the analytics endpoints answer and emails it to the
 * requester. Same access rule as the analyses: drivers get 403 and a parking lot of another
 * institution reads as missing (404). Only CSV can be produced for now (PDF answers 422).
 */
@Service
public class AnalyticsReportCommandServiceImpl implements AnalyticsReportCommandService {

    private static final DateTimeFormatter FILE_DATE = DateTimeFormatter.BASIC_ISO_DATE.withZone(ZoneOffset.UTC);

    private final ParkingStaffAccess staffAccess;
    private final AnalyticsQueryService analytics;
    private final RequesterEmailPort requester;
    private final ReportDeliveryService delivery;

    public AnalyticsReportCommandServiceImpl(
            ParkingStaffAccess staffAccess,
            AnalyticsQueryService analytics,
            RequesterEmailPort requester,
            ReportDeliveryService delivery
    ) {
        this.staffAccess = staffAccess;
        this.analytics = analytics;
        this.requester = requester;
        this.delivery = delivery;
    }

    @Override
    public String handle(ExportAnalyticsReportCommand command) {
        staffAccess.requireReadableLot(command.parkingLotId());
        if (command.format() != ReportFormat.CSV) {
            throw new ReportFormatNotAvailableException(
                    "Only CSV reports are available; " + command.format() + " is not available yet.");
        }
        String email = requester.currentUserEmail();
        var csv = new AnalyticsReportCsv(command.parkingLotId(), command.period());
        for (var section : command.sections()) {
            switch (section) {
                case OCCUPANCY -> csv.occupancy(analytics.handle(new GetOccupancyHistoryQuery(
                        command.parkingLotId(), null, command.period(), Granularity.HOUR)));
                case ACCURACY -> csv.accuracy(analytics.handle(new GetPredictionAccuracyQuery(
                        command.parkingLotId(), command.period())));
                case ALERTS -> csv.alerts();
            }
        }
        delivery.send(email, fileName(command), csv.content());
        return email;
    }

    private static String fileName(ExportAnalyticsReportCommand command) {
        return "quadrapp-analytics-lot-" + command.parkingLotId() + "-"
                + FILE_DATE.format(command.period().from()) + "-" + FILE_DATE.format(command.period().to()) + ".csv";
    }
}
