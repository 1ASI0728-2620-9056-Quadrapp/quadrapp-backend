package com.upc.quadrapp.iam.application.internal.outboundservices.persistence;

import com.upc.quadrapp.iam.domain.model.entities.InstitutionDomain;

import java.util.List;
import java.util.Optional;

public interface InstitutionDomainPersistencePort {
    InstitutionDomain save(InstitutionDomain institutionDomain);
    Optional<InstitutionDomain> findById(Long domainId);
    /**
     * The verified domain that enables new accounts, if any: a domain can be claimed by several
     * institutions but verified for one, and a retired domain enables no new account.
     */
    Optional<InstitutionDomain> findVerifiedByDomain(String domain);

    /**
     * Whether the domain was verified for the institution, even if it was retired later: the
     * accounts already verified on a retired domain keep their access.
     */
    boolean wasVerifiedForInstitution(Long institutionId, String domain);

    /** Whether any institution claims the domain; retired domains are not counted. */
    boolean existsByDomain(String domain);

    /** Whether the institution claims the domain; retired domains are not counted. */
    boolean existsByInstitutionIdAndDomain(Long institutionId, String domain);

    /** The domains of the institution, without the retired ones. */
    List<InstitutionDomain> findByInstitutionId(Long institutionId);
}

