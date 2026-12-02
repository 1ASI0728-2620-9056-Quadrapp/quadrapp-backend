package com.upc.quadrapp.parkingsensing.domain.model.commands;

public record ReplaceDeviceCommand(Long deviceId, String hardwareId, String firmwareVersion, Long actorId) {
    public ReplaceDeviceCommand {
        if (deviceId == null || deviceId <= 0) throw new IllegalArgumentException("deviceId must be positive.");
        if (hardwareId == null || hardwareId.isBlank()) throw new IllegalArgumentException("hardwareId is required.");
    }
}
