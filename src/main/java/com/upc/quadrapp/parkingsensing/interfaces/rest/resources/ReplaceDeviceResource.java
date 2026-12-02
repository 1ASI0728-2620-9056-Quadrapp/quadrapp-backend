package com.upc.quadrapp.parkingsensing.interfaces.rest.resources;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReplaceDeviceResource(@NotBlank @Size(max = 80) String hardwareId,
                                    @Size(max = 30) String firmwareVersion) {}
