package com.upc.quadrapp.analytics.application.internal.outboundservices.acl;

import com.upc.quadrapp.analytics.domain.model.valueobjects.AnalysisPeriod;
import com.upc.quadrapp.analytics.domain.model.valueobjects.Granularity;
import com.upc.quadrapp.analytics.domain.model.valueobjects.OccupancyBucket;

import java.time.ZoneId;
import java.util.List;

/** Occupancy history kept by Occupancy (Conformist: Analytics adopts its model). */
public interface OccupancyHistoryPort {

    List<OccupancyBucket> occupancy(Long parkingLotId, Long zoneId, AnalysisPeriod period,
                                    Granularity granularity, ZoneId timeZone);
}
