package com.upc.quadrapp.iam.interfaces.rest.resources;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Partial update of a user. The only supported change is its role, which must be one of the
 * roles assigned by invitation.
 */
public record UpdateUserResource(
        @NotNull @Pattern(regexp = "ADMIN|OPERATOR", message = "must be ADMIN or OPERATOR") String role) {}
