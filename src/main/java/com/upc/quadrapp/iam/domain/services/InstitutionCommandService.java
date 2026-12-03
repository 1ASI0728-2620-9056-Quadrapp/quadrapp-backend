package com.upc.quadrapp.iam.domain.services;

import com.upc.quadrapp.iam.domain.model.commands.UpdateInstitutionCommand;
import com.upc.quadrapp.iam.domain.model.aggregates.Institution;
import com.upc.quadrapp.iam.domain.model.entities.InstitutionDomain;
import com.upc.quadrapp.iam.domain.model.commands.CreateInstitutionCommand;
import com.upc.quadrapp.iam.domain.model.commands.AddInstitutionDomainCommand;
import com.upc.quadrapp.iam.domain.model.commands.RetireInstitutionDomainCommand;
import com.upc.quadrapp.iam.domain.model.commands.VerifyInstitutionDomainCommand;

public interface InstitutionCommandService {

    Institution handle(CreateInstitutionCommand command);

    Institution handle(UpdateInstitutionCommand command);

    InstitutionDomain handle(AddInstitutionDomainCommand command);

    InstitutionDomain handle(VerifyInstitutionDomainCommand command);

    void handle(RetireInstitutionDomainCommand command);
}

