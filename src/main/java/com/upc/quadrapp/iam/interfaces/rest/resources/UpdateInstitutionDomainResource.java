package com.upc.quadrapp.iam.interfaces.rest.resources;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Partial update of an institution domain. {@code status} is {@code VERIFIED}, to verify the
 * domain, or {@code RETIRED}, to retire it.
 */
public record UpdateInstitutionDomainResource(
        @NotNull @Pattern(regexp = "VERIFIED|RETIRED", message = "must be VERIFIED or RETIRED") String status) {

    public boolean retires() {
        return "RETIRED".equals(status);
    }
}
