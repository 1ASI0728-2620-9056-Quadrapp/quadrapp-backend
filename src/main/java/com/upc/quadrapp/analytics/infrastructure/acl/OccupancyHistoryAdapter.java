package com.upc.quadrapp.analytics.infrastructure.acl;

import com.upc.quadrapp.analytics.application.internal.outboundservices.acl.OccupancyHistoryPort;
import com.upc.quadrapp.analytics.domain.model.valueobjects.AnalysisPeriod;
import com.upc.quadrapp.analytics.domain.model.valueobjects.Granularity;
import com.upc.quadrapp.analytics.domain.model.valueobjects.OccupancyBucket;
import com.upc.quadrapp.occupancy.interfaces.acl.OccupancyContextFacade;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.util.List;

/** Anticorruption layer to Occupancy: reads its per-minute snapshot history, aggregated. */
@Component
public class OccupancyHistoryAdapter implements OccupancyHistoryPort {

    private final OccupancyContextFacade occupancy;

    public OccupancyHistoryAdapter(OccupancyContextFacade occupancy) {
        this.occupancy = occupancy;
    }

    @Override
    public List<OccupancyBucket> occupancy(Long parkingLotId, Long zoneId, AnalysisPeriod period,
                                           Granularity granularity, ZoneId timeZone) {
        return occupancy.occupancyHistory(parkingLotId, zoneId, period.from(), period.to(), granularity.name(), timeZone)
                .stream()
                .map(view -> new OccupancyBucket(view.start(), view.averageOccupancyPct(),
                        view.peakOccupancyPct(), view.samples()))
                .toList();
    }
}
