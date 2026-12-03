package com.upc.quadrapp.parkingconfiguration.infrastructure.persistence.jpa.repositories;

import com.upc.quadrapp.parkingconfiguration.infrastructure.persistence.jpa.entities.SpaceJpaEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.upc.quadrapp.parkingconfiguration.domain.model.valueobjects.SpaceType;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SpaceJpaRepository
        extends JpaRepository<SpaceJpaEntity, Long> {

    List<SpaceJpaEntity> findByLevelId(Long levelId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select space from SpaceJpaEntity space where space.id = :id")
    Optional<SpaceJpaEntity> findByIdForOccupancyUpdate(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE SpaceJpaEntity space
            SET space.label = :label,
                space.type = :type,
                space.active = :active,
                space.updatedAt = :updatedAt
            WHERE space.id = :id
            """)
    int updateDefinition(@Param("id") Long id,
                         @Param("label") String label,
                         @Param("type") SpaceType type,
                         @Param("active") boolean active,
                         @Param("updatedAt") Instant updatedAt);

    boolean existsByLevelIdAndLabel(
            Long levelId,
            String label
    );
}
