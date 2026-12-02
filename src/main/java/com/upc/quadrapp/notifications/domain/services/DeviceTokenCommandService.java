package com.upc.quadrapp.notifications.domain.services;

import com.upc.quadrapp.notifications.domain.model.commands.RegisterDeviceTokenCommand;
import com.upc.quadrapp.notifications.domain.model.commands.UnregisterDeviceTokenCommand;

public interface DeviceTokenCommandService {

    void handle(RegisterDeviceTokenCommand command);

    /** Public and idempotent: an unknown token is already unregistered. */
    void handle(UnregisterDeviceTokenCommand command);
}
