package com.upc.quadrapp.notifications.infrastructure.persistence.jpa.repositories;

import com.upc.quadrapp.notifications.infrastructure.persistence.jpa.entities.AlertSubscriptionJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AlertSubscriptionJpaRepository extends JpaRepository<AlertSubscriptionJpaEntity, Long> {

    Optional<AlertSubscriptionJpaEntity> findByIdAndUserId(Long id, Long userId);

    List<AlertSubscriptionJpaEntity> findByUserIdOrderById(Long userId);

    List<AlertSubscriptionJpaEntity> findByParkingLotIdAndActiveTrue(Long parkingLotId);

    List<AlertSubscriptionJpaEntity> findByInstitutionIdAndActiveTrue(Long institutionId);
}
