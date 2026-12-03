package com.upc.quadrapp.parkingconfiguration.infrastructure.persistence.jpa.repositories;

import com.upc.quadrapp.parkingconfiguration.infrastructure.persistence.jpa.entities.ParkingLotJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

import java.util.List;

public interface ParkingLotJpaRepository
        extends JpaRepository<ParkingLotJpaEntity, Long> {

    List<ParkingLotJpaEntity> findByInstitutionId(
            Long institutionId
    );

    @Query("SELECT lot.id FROM ParkingLotJpaEntity lot WHERE lot.active = true ORDER BY lot.id")
    List<Long> findActiveIds();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE ParkingLotJpaEntity lot
            SET lot.layoutVersion = lot.layoutVersion + 1,
                lot.layoutPublishedAt = :publishedAt,
                lot.updatedAt = :publishedAt
            WHERE lot.id = :id
            """)
    int incrementLayoutVersion(@Param("id") Long id, @Param("publishedAt") Instant publishedAt);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE ParkingLotJpaEntity lot
            SET lot.layoutVersion = lot.layoutVersion + 1,
                lot.layoutPublishedAt = :publishedAt,
                lot.updatedAt = :publishedAt
            WHERE lot.id = :id
              AND lot.layoutVersion = :baseVersion
            """)
    int incrementLayoutVersionFrom(@Param("id") Long id,
                                   @Param("baseVersion") int baseVersion,
                                   @Param("publishedAt") Instant publishedAt);

    boolean existsByInstitutionIdAndName(
            Long institutionId,
            String name
    );
}
