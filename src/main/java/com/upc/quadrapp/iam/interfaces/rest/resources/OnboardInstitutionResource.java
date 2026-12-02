package com.upc.quadrapp.iam.interfaces.rest.resources;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record OnboardInstitutionResource(@NotBlank @Size(max = 150) String name,
                                         @NotEmpty @Size(max = 20) List<@NotBlank String> domains,
                                         @NotBlank @Email String adminEmail) {}
