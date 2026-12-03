package com.upc.quadrapp.parkingsensing.domain.services;

import com.upc.quadrapp.parkingsensing.domain.model.aggregates.Device;
import com.upc.quadrapp.parkingsensing.domain.model.commands.*;
import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.GatewayKey;

public interface DeviceCommandService {
    Device handle(RegisterDeviceCommand command);
    Device handle(AssignDeviceCommand command);
    Device handle(DecommissionDeviceCommand command);

    /** Retires the device and registers the one that inherits its assignment; returns the new one. */
    Device handle(ReplaceDeviceCommand command);

    /** The key is returned only here: just its hash is stored. */
    GatewayKey handle(IssueGatewayKeyCommand command);
}
