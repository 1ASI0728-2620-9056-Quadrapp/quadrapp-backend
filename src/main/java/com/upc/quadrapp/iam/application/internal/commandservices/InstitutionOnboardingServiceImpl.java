package com.upc.quadrapp.iam.application.internal.commandservices;

import com.upc.quadrapp.iam.domain.model.aggregates.Institution;
import com.upc.quadrapp.iam.domain.model.commands.AddInstitutionDomainCommand;
import com.upc.quadrapp.iam.domain.model.commands.CreateInstitutionCommand;
import com.upc.quadrapp.iam.domain.model.commands.InviteUserCommand;
import com.upc.quadrapp.iam.domain.model.commands.OnboardInstitutionCommand;
import com.upc.quadrapp.iam.domain.model.commands.VerifyInstitutionDomainCommand;
import com.upc.quadrapp.iam.domain.model.valueobjects.Roles;
import com.upc.quadrapp.iam.domain.services.InstitutionCommandService;
import com.upc.quadrapp.iam.domain.services.InstitutionOnboardingService;
import com.upc.quadrapp.iam.domain.services.UserCommandService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs the existing commands in one transaction, so their rules stay in one place. The invitation
 * email is sent after the commit.
 */
@Service
@RequiredArgsConstructor
public class InstitutionOnboardingServiceImpl implements InstitutionOnboardingService {

    private final InstitutionCommandService institutions;
    private final UserCommandService users;

    @Override
    @Transactional
    public Institution handle(OnboardInstitutionCommand command) {
        Long actorId = command.requestedByUserId();
        Institution institution = institutions.handle(new CreateInstitutionCommand(command.name(), actorId));
        for (String domain : command.domains()) {
            var added = institutions.handle(new AddInstitutionDomainCommand(institution.getId(), domain, actorId));
            institutions.handle(new VerifyInstitutionDomainCommand(added.getId(), actorId));
        }
        users.handle(new InviteUserCommand(institution.getId(), actorId, command.adminEmail(), Roles.ADMIN));
        return institution;
    }
}
