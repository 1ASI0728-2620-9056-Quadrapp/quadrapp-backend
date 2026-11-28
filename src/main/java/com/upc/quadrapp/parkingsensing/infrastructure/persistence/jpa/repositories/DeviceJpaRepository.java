package com.upc.quadrapp.parkingsensing.infrastructure.persistence.jpa.repositories;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import com.upc.quadrapp.parkingsensing.infrastructure.persistence.jpa.entities.DeviceJpaEntity;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeviceJpaRepository extends JpaRepository<DeviceJpaEntity, Long> {
    Optional<DeviceJpaEntity> findByHardwareId(String hardwareId);
    List<DeviceJpaEntity> findByInstitutionIdAndParkingLotId(Long institutionId, Long parkingLotId);
    boolean existsByHardwareId(String hardwareId);
    boolean existsBySpaceIdAndIdNot(Long spaceId, Long excludedId);
    boolean existsBySpaceId(Long spaceId);
    List<DeviceJpaEntity> findByGatewayId(Long gatewayId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = "UPDATE sensing.devices SET api_key_hash = :hash WHERE id = :id")
    void updateApiKeyHash(@Param("id") Long id, @Param("hash") String hash);

    @Query(nativeQuery = true, value = """
            SELECT id FROM sensing.devices
            WHERE status IN ('OPERATIONAL', 'LOW_BATTERY')
              AND COALESCE(last_seen_at, created_at)
                  + make_interval(secs => expected_report_interval_s + :graceSeconds) < CAST(:now AS timestamptz)
            ORDER BY id
            """)
    List<Long> findSilentIds(@Param("now") Instant now, @Param("graceSeconds") double graceSeconds);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = """
            UPDATE sensing.devices SET status = 'UNREACHABLE', updated_at = CAST(:now AS timestamptz)
            WHERE id = :id AND status IN ('OPERATIONAL', 'LOW_BATTERY')
              AND last_seen_at IS NOT DISTINCT FROM CAST(:lastSeenAt AS timestamptz)
            """)
    int markUnreachable(@Param("id") Long id, @Param("lastSeenAt") Instant lastSeenAt, @Param("now") Instant now);

    @Query("SELECT MAX(d.lastSeenAt) FROM DeviceJpaEntity d WHERE d.parkingLotId = :lotId")
    Instant lastReportOf(@Param("lotId") Long lotId);
}
