package com.upc.quadrapp.iam.domain.model.valueobjects;

import com.upc.quadrapp.iam.domain.model.aggregates.Institution;
import com.upc.quadrapp.iam.domain.model.aggregates.User;
import com.upc.quadrapp.iam.domain.model.entities.InstitutionDomain;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** An institution as the platform sees it: its domains and its first administrator. */
public record InstitutionDirectoryEntry(Institution institution, InstitutionStatus status,
                                        List<InstitutionDomain> domains, Optional<User> firstAdministrator) {

    public static InstitutionDirectoryEntry of(Institution institution, List<InstitutionDomain> domains,
                                               List<User> users) {
        List<User> administrators = users.stream()
                .filter(user -> user.getRole() == Roles.ADMIN)
                .sorted(Comparator.comparing(User::getCreatedAt).thenComparing(User::getId))
                .toList();
        boolean accepted = administrators.stream().anyMatch(user -> user.getStatus() == UserStatus.ACTIVE);
        InstitutionStatus status = !institution.isActive() ? InstitutionStatus.INACTIVE
                : accepted ? InstitutionStatus.ACTIVE : InstitutionStatus.ONBOARDING;
        return new InstitutionDirectoryEntry(institution, status,
                domains.stream().sorted(Comparator.comparing(InstitutionDomain::getId)).toList(),
                administrators.stream().findFirst());
    }

    /** Looks in the name, the domains and the first administrator, ignoring case. */
    public boolean matches(String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String text = search.trim().toLowerCase(Locale.ROOT);
        return contains(institution.getName(), text)
                || domains.stream().anyMatch(domain -> contains(domain.getDomain().value(), text))
                || firstAdministrator.filter(user -> contains(user.getEmail().value(), text)
                        || contains(user.getFullName(), text)).isPresent();
    }

    private static boolean contains(String value, String text) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(text);
    }
}
