package com.upc.quadrapp.iam.domain.model.commands;

/**
 * Retires an email domain of an institution: the domain stops enabling registrations and can be
 * claimed again, by this institution or another one.
 */
public record RetireInstitutionDomainCommand(
        Long institutionId,
        Long institutionDomainId,
        Long requestedByUserId) {}
