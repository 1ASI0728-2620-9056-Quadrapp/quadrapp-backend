package com.upc.quadrapp.console.application;

import com.upc.quadrapp.iam.interfaces.acl.IamContextFacade;
import com.upc.quadrapp.occupancy.interfaces.acl.OccupancyContextFacade;
import com.upc.quadrapp.parkingconfiguration.interfaces.acl.ParkingConfigurationContextFacade;
import com.upc.quadrapp.parkingsensing.interfaces.acl.ParkingSensingContextFacade;
import com.upc.quadrapp.prediction.interfaces.acl.PredictionContextFacade;
import com.upc.quadrapp.prediction.interfaces.acl.PredictionContextFacade.ForecastView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Composes the operation console (US29, TS17) from Occupancy, Parking Sensing and Prediction. It is
 * not a bounded context: it owns no data and only reads the facades. Flow and saturation are
 * optional: when one fails, the rest is still answered and the section is listed as unavailable.
 */
@Service
public class ConsoleOverviewService {

    public static final String SATURATION = "saturation";
    public static final String FLOW = "flow";

    private static final Logger LOGGER = LoggerFactory.getLogger(ConsoleOverviewService.class);
    private static final Set<String> OPERATION_ROLES = Set.of("ADMIN", "OPERATOR");

    private final IamContextFacade iam;
    private final ParkingConfigurationContextFacade configuration;
    private final OccupancyContextFacade occupancy;
    private final ParkingSensingContextFacade sensing;
    private final PredictionContextFacade prediction;
    private final Clock clock;

    public ConsoleOverviewService(IamContextFacade iam, ParkingConfigurationContextFacade configuration,
                                  OccupancyContextFacade occupancy, ParkingSensingContextFacade sensing,
                                  PredictionContextFacade prediction, @Qualifier("parkingSensingClock") Clock clock) {
        this.iam = iam;
        this.configuration = configuration;
        this.occupancy = occupancy;
        this.sensing = sensing;
        this.prediction = prediction;
        this.clock = clock;
    }

    /** Empty when the parking lot does not exist or belongs to another institution. */
    public Optional<ConsoleOverview> overview(Long parkingLotId) {
        if (!OPERATION_ROLES.contains(iam.getCurrentUser().role())) {
            throw new AccessDeniedException("Operation role is required.");
        }
        return configuration.consoleProfileOf(parkingLotId).map(profile -> {
            Instant now = clock.instant();
            List<String> unavailable = new ArrayList<>();
            var counts = occupancy.occupancyByParkingLot(parkingLotId);
            Optional<Instant> lastReport = sensing.lastReportOf(parkingLotId);
            Duration maxAge = Duration.ofSeconds(profile.staleAfterSeconds());
            return new ConsoleOverview(
                    parkingLotId,
                    counts.totalSpaces(),
                    counts.freeCount(),
                    counts.occupiedCount(),
                    counts.unknownCount(),
                    flow(parkingLotId, profile.flowWindowMinutes(), now, unavailable),
                    saturation(parkingLotId, now, unavailable),
                    lastReport.orElse(counts.takenAt()),
                    now,
                    profile.staleAfterSeconds(),
                    lastReport.map(at -> at.plus(maxAge).isBefore(now)).orElse(true),
                    List.copyOf(unavailable));
        });
    }

    private ConsoleOverview.Flow flow(Long parkingLotId, int windowMinutes, Instant now, List<String> unavailable) {
        try {
            // One read of the window per access; the lot totals are its sums, so they always add up.
            List<ConsoleOverview.AccessFlow> accesses = occupancy
                    .flowByAccessSince(parkingLotId, now.minus(Duration.ofMinutes(windowMinutes))).stream()
                    .map(view -> new ConsoleOverview.AccessFlow(view.accessId(), view.entries(), view.exits()))
                    .toList();
            if (accesses.isEmpty()) {
                return null;
            }
            return new ConsoleOverview.Flow(
                    accesses.stream().mapToLong(ConsoleOverview.AccessFlow::entries).sum(),
                    accesses.stream().mapToLong(ConsoleOverview.AccessFlow::exits).sum(),
                    windowMinutes,
                    accesses);
        } catch (RuntimeException failure) {
            LOGGER.warn("Flow of parking lot {} is not available for the console.", parkingLotId, failure);
            unavailable.add(FLOW);
            return null;
        }
    }

    private ConsoleOverview.Saturation saturation(Long parkingLotId, Instant now, List<String> unavailable) {
        try {
            List<ForecastView> valid = prediction.latestForecasts(parkingLotId).stream()
                    .filter(forecast -> forecast.targetAt().isAfter(now))
                    .toList();
            if (valid.isEmpty()) {
                // Without a valid forecast nothing can be said, which is not "no saturation expected".
                unavailable.add(SATURATION);
                return null;
            }
            return valid.stream()
                    .filter(forecast -> forecast.saturationExpectedAt() != null)
                    .min(Comparator.comparing(ForecastView::saturationExpectedAt))
                    .map(forecast -> new ConsoleOverview.Saturation(forecast.saturationExpectedAt(),
                            forecast.expectedOccupancyPct()))
                    .orElse(null);
        } catch (RuntimeException failure) {
            LOGGER.warn("Forecasts of parking lot {} are not available for the console.", parkingLotId, failure);
            unavailable.add(SATURATION);
            return null;
        }
    }
}
