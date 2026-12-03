package com.upc.quadrapp.iam.interfaces.rest.resources;

import jakarta.validation.constraints.Size;

public record UpdateInstitutionResource(@Size(min = 1, max = 150) String name, Boolean active) {}
