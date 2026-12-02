package com.upc.quadrapp.parkingsensing.domain.model.commands;

/** Issues a new HTTP ingestion key for a gateway; the previous one stops working. */
public record IssueGatewayKeyCommand(Long deviceId) {
    public IssueGatewayKeyCommand {
        if (deviceId == null || deviceId <= 0) throw new IllegalArgumentException("deviceId must be positive.");
    }
}
