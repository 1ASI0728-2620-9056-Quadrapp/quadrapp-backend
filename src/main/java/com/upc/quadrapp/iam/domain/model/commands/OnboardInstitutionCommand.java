package com.upc.quadrapp.iam.domain.model.commands;

import java.util.List;

/** Creates an institution with its verified email domains and invites its first administrator. */
public record OnboardInstitutionCommand(String name, List<String> domains, String adminEmail,
                                        Long requestedByUserId) {
    public OnboardInstitutionCommand {
        if (domains == null || domains.isEmpty()) {
            throw new IllegalArgumentException("At least one email domain is required.");
        }
        domains = List.copyOf(domains);
    }
}
