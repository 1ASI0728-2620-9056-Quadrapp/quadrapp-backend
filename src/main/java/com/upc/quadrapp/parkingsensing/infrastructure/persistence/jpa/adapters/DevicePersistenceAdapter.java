package com.upc.quadrapp.parkingsensing.infrastructure.persistence.jpa.adapters;

import java.time.Duration;
import java.time.Instant;
import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.persistence.DevicePersistencePort;
import com.upc.quadrapp.parkingsensing.domain.model.aggregates.Device;

import com.upc.quadrapp.parkingsensing.infrastructure.persistence.jpa.mappers.ParkingSensingJpaMapper;
import com.upc.quadrapp.parkingsensing.infrastructure.persistence.jpa.repositories.DeviceJpaRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class DevicePersistenceAdapter
        implements DevicePersistencePort {

    private final DeviceJpaRepository repository;
    private final ParkingSensingJpaMapper mapper;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public Device save(Device device) {
        var saved = repository.saveAndFlush(
                mapper.toJpa(device)
        );

        // Refresh also loads the derived institutionId.
        entityManager.refresh(saved);

        return mapper.toDomain(saved);
    }

    @Override
    public Optional<Device> findById(Long id) {
        return repository.findById(id)
                .map(mapper::toDomain);
    }

    @Override
    public Optional<Device> findByHardwareId(String hardwareId) {
        return repository.findByHardwareId(hardwareId)
                .map(mapper::toDomain);
    }

    @Override
    public List<Device> findByInstitutionIdAndParkingLotId(
            Long institutionId,
            Long parkingLotId
    ) {
        return repository.findByInstitutionIdAndParkingLotId(
                        institutionId,
                        parkingLotId
                ).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public List<Device> findByGatewayId(Long gatewayId) {
        return repository.findByGatewayId(gatewayId).stream().map(mapper::toDomain).toList();
    }

    @Override
    @Transactional
    public void updateApiKeyHash(Long deviceId, String apiKeyHash) {
        repository.updateApiKeyHash(deviceId, apiKeyHash);
    }

    @Override
    public List<Device> findSilentSince(Instant now, Duration grace) {
        return repository.findAllById(repository.findSilentIds(now, grace.toSeconds()))
                .stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    @Transactional
    public boolean markUnreachable(Device device, Instant now) {
        return repository.markUnreachable(device.getId(), device.getLastSeenAt(), now) == 1;
    }

    @Override
    public Optional<Instant> lastReportOf(Long parkingLotId) {
        return Optional.ofNullable(repository.lastReportOf(parkingLotId));
    }

    @Override
    public List<Device> findAll() {
        return repository.findAll().stream().map(mapper::toDomain).toList();
    }

    @Override
    public boolean existsByHardwareId(String hardwareId) {
        return repository.existsByHardwareId(hardwareId);
    }

    @Override
    public boolean existsAssignedSpaceExcludingDevice(
            Long spaceId,
            Long excludedDeviceId
    ) {
        if (excludedDeviceId == null) {
            return repository.existsBySpaceId(spaceId);
        }

        return repository.existsBySpaceIdAndIdNot(
                spaceId,
                excludedDeviceId
        );
    }
}
