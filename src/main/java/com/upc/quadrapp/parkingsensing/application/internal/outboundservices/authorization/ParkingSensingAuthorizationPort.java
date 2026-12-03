package com.upc.quadrapp.parkingsensing.application.internal.outboundservices.authorization;

public interface ParkingSensingAuthorizationPort {
    void requireInstitutionRead(Long institutionId);
    /** ADMIN or OPERATOR of the institution, or a platform administrator. */
    void requireInstitutionStaff(Long institutionId);
    void requireInstitutionWrite(Long institutionId);
    void requireIncidentResolver(Long actorUserId, Long institutionId);
}