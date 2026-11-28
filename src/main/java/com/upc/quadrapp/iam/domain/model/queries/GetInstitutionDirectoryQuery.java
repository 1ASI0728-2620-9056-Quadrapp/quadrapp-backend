package com.upc.quadrapp.iam.domain.model.queries;

import com.upc.quadrapp.iam.domain.model.valueobjects.InstitutionStatus;

/** A blank search or null status does not filter. */
public record GetInstitutionDirectoryQuery(String search, InstitutionStatus status) {}
