package com.upc.quadrapp.iam.domain.services;

import com.upc.quadrapp.iam.domain.model.aggregates.Institution;
import com.upc.quadrapp.iam.domain.model.commands.OnboardInstitutionCommand;

public interface InstitutionOnboardingService {

    /** All or nothing: with any conflict, nothing is created and no email is sent. */
    Institution handle(OnboardInstitutionCommand command);
}
