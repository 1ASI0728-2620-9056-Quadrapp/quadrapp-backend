package com.upc.quadrapp.iam.domain.model.commands;

/** A null name or active flag stays as it is. */
public record UpdateInstitutionCommand(Long institutionId, String name, Boolean active, Long requestedByUserId) {}
