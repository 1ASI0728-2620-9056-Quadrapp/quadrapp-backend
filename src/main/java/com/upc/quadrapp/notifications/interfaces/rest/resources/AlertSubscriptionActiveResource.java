package com.upc.quadrapp.notifications.interfaces.rest.resources;

import jakarta.validation.constraints.NotNull;

public record AlertSubscriptionActiveResource(@NotNull Boolean active) {}
