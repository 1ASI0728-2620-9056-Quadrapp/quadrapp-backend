package com.upc.quadrapp.notifications.interfaces.rest.resources;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The token travels in the body, never in the URL, where it would end up in server logs. */
public record UnregisterDeviceTokenResource(@NotBlank @Size(max = 512) String token) {}
