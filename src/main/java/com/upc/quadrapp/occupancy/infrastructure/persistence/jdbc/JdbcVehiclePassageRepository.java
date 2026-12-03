package com.upc.quadrapp.occupancy.infrastructure.persistence.jdbc;

import java.util.List;
import java.util.Optional;
import com.upc.quadrapp.occupancy.application.internal.outboundservices.persistence.VehiclePassagePersistencePort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;

/** Vehicle passages, kept 7 days; the eventId of Parking Sensing keeps each passage unique. */
@Repository
public class JdbcVehiclePassageRepository implements VehiclePassagePersistencePort {

    private final JdbcTemplate jdbc;

    public JdbcVehiclePassageRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean appendIfAbsent(String eventId, Long tenantId, Long parkingLotId, Long accessPointId,
                                  boolean entering, Instant passedAt, Instant recordedAt) {
        return jdbc.update("""
                INSERT INTO occupancy.vehicle_passages
                    (event_id, tenant_id, parking_lot_id, access_point_id, direction, passed_at, recorded_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (event_id) DO NOTHING
                """, eventId, tenantId, parkingLotId, accessPointId, entering ? "IN" : "OUT",
                Timestamp.from(passedAt), Timestamp.from(recordedAt)) == 1;
    }

    @Override
    public Optional<Flow> flowSince(Long parkingLotId, Instant since) {
        return jdbc.query("""
                SELECT COUNT(DISTINCT access.access_point_id) AS accesses,
                       COUNT(*) FILTER (WHERE passage.direction = 'IN') AS entries,
                       COUNT(*) FILTER (WHERE passage.direction = 'OUT') AS exits
                FROM occupancy.lot_access_points access
                LEFT JOIN occupancy.vehicle_passages passage
                       ON passage.access_point_id = access.access_point_id
                      AND passage.parking_lot_id = access.parking_lot_id
                      AND passage.passed_at >= ?
                WHERE access.parking_lot_id = ? AND access.flow_counting
                """, (row, number) -> row.getLong("accesses") == 0
                        ? Optional.<Flow>empty()
                        : Optional.of(new Flow(row.getLong("entries"), row.getLong("exits"))),
                Timestamp.from(since), parkingLotId).getFirst();
    }

    @Override
    public List<AccessFlow> flowByAccessSince(Long parkingLotId, Instant since) {
        // Same join and filters as flowSince, grouped by access, so the items add up to its totals.
        return jdbc.query("""
                SELECT access.access_point_id,
                       COUNT(*) FILTER (WHERE passage.direction = 'IN') AS entries,
                       COUNT(*) FILTER (WHERE passage.direction = 'OUT') AS exits
                FROM occupancy.lot_access_points access
                LEFT JOIN occupancy.vehicle_passages passage
                       ON passage.access_point_id = access.access_point_id
                      AND passage.parking_lot_id = access.parking_lot_id
                      AND passage.passed_at >= ?
                WHERE access.parking_lot_id = ? AND access.flow_counting
                GROUP BY access.access_point_id
                ORDER BY access.access_point_id
                """, (row, number) -> new AccessFlow(row.getLong("access_point_id"), row.getLong("entries"),
                        row.getLong("exits")),
                Timestamp.from(since), parkingLotId);
    }

    @Override
    public int deletePassedBefore(Instant cutoff) {
        return jdbc.update("DELETE FROM occupancy.vehicle_passages WHERE passed_at < ?", Timestamp.from(cutoff));
    }
}
