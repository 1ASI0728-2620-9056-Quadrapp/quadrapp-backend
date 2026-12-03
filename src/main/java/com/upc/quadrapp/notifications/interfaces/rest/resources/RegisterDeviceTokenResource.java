package com.upc.quadrapp.notifications.interfaces.rest.resources;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.upc.quadrapp.notifications.domain.model.valueobjects.DevicePlatform;

public record RegisterDeviceTokenResource(@NotBlank @Size(max = 512) String token, @NotNull DevicePlatform platform) {}
