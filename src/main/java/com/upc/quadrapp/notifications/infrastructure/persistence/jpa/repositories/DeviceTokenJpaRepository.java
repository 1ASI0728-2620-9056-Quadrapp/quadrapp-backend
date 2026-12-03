package com.upc.quadrapp.notifications.infrastructure.persistence.jpa.repositories;

import com.upc.quadrapp.notifications.infrastructure.persistence.jpa.entities.DeviceTokenJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DeviceTokenJpaRepository extends JpaRepository<DeviceTokenJpaEntity, Long> {

    Optional<DeviceTokenJpaEntity> findByToken(String token);

    List<DeviceTokenJpaEntity> findByUserIdAndValidTrue(Long userId);

    @Modifying
    @Query("DELETE FROM DeviceTokenJpaEntity token WHERE token.token = :token")
    int deleteByToken(@Param("token") String token);
}
