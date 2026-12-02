package com.upc.quadrapp.iam.interfaces.rest.resources;

import com.upc.quadrapp.iam.domain.model.valueobjects.InstitutionDirectoryEntry;
import com.upc.quadrapp.iam.interfaces.rest.transform.InstitutionDomainResourceFromEntityAssembler;

import java.time.Instant;
import java.util.List;

public record InstitutionDirectoryResource(Long id, String name, String status, List<InstitutionDomainResource> domains,
                                           FirstAdministrator firstAdministrator, Instant createdAt) {

    /** {@code status} is INVITED until the invitation is accepted. */
    public record FirstAdministrator(Long id, String email, String fullName, String status) {}

    public static InstitutionDirectoryResource from(InstitutionDirectoryEntry entry) {
        return new InstitutionDirectoryResource(
                entry.institution().getId(),
                entry.institution().getName(),
                entry.status().name(),
                entry.domains().stream().map(InstitutionDomainResourceFromEntityAssembler::toResourceFromEntity).toList(),
                entry.firstAdministrator()
                        .map(user -> new FirstAdministrator(user.getId(), user.getEmail().value(), user.getFullName(),
                                user.getStatus().name()))
                        .orElse(null),
                entry.institution().getCreatedAt());
    }
}
