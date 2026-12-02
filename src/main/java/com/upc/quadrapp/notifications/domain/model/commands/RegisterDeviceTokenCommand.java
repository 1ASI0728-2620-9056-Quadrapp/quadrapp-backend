package com.upc.quadrapp.notifications.domain.model.commands;

import com.upc.quadrapp.notifications.domain.model.valueobjects.DevicePlatform;

public record RegisterDeviceTokenCommand(String token, DevicePlatform platform) {}
