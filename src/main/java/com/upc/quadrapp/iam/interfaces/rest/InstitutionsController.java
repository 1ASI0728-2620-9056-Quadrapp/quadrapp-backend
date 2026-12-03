package com.upc.quadrapp.iam.interfaces.rest;

import com.upc.quadrapp.iam.domain.model.commands.OnboardInstitutionCommand;
import com.upc.quadrapp.iam.domain.model.commands.UpdateInstitutionCommand;
import com.upc.quadrapp.iam.domain.model.queries.GetInstitutionDirectoryQuery;
import com.upc.quadrapp.iam.domain.model.valueobjects.InstitutionStatus;
import com.upc.quadrapp.iam.domain.services.InstitutionOnboardingService;
import com.upc.quadrapp.iam.application.internal.outboundservices.security.CurrentUserService;

import com.upc.quadrapp.iam.domain.model.commands.AddInstitutionDomainCommand;
import com.upc.quadrapp.iam.domain.model.commands.CreateInstitutionCommand;
import com.upc.quadrapp.iam.domain.model.commands.RetireInstitutionDomainCommand;
import com.upc.quadrapp.iam.domain.model.commands.VerifyInstitutionDomainCommand;
import com.upc.quadrapp.iam.domain.model.queries.GetInstitutionByIdQuery;
import com.upc.quadrapp.iam.domain.model.queries.GetInstitutionDomainsQuery;
import com.upc.quadrapp.iam.domain.model.queries.GetUsersByInstitutionQuery;
import com.upc.quadrapp.iam.domain.services.InstitutionCommandService;
import com.upc.quadrapp.iam.domain.services.InstitutionQueryService;
import com.upc.quadrapp.iam.domain.services.UserQueryService;

import com.upc.quadrapp.iam.interfaces.rest.resources.*;
import com.upc.quadrapp.iam.interfaces.rest.transform.InstitutionDomainResourceFromEntityAssembler;
import com.upc.quadrapp.iam.interfaces.rest.transform.InstitutionResourceFromEntityAssembler;
import com.upc.quadrapp.iam.interfaces.rest.transform.UserResourceFromEntityAssembler;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/iam/institutions", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Institutions", description = "Institution and verified domain management")
public class InstitutionsController {

    private final InstitutionCommandService institutionCommandService;
    private final InstitutionOnboardingService institutionOnboardingService;
    private final InstitutionQueryService institutionQueryService;
    private final UserQueryService userQueryService;
    private final CurrentUserService currentUserService;

    @Operation(
            operationId = "createInstitution",
            summary = "Create an institution",
            description = "Platform administrators only. Creates an active institution (201); 400 for invalid "
                    + "data, 403 for other roles and 409 when the name is already registered."
    )
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<InstitutionResource> create(
            @Valid @RequestBody CreateInstitutionResource resource
    ) {
        Long actorId = currentUserService.requireAuthenticatedUserId();

        var institution = institutionCommandService.handle(
                new CreateInstitutionCommand(
                        resource.name(),
                        actorId
                )
        );

        return ResponseEntity
                .created(Locations.of("/api/v1/iam/institutions/{id}", institution.getId()))
                .body(
                        InstitutionResourceFromEntityAssembler
                                .toResourceFromEntity(institution)
                );
    }

    @Operation(
            operationId = "onboardInstitution",
            summary = "Onboard an institution with its domains and first administrator",
            description = "Platform administrators only. Creates the institution and its verified email domains and "
                    + "invites the first administrator, all or nothing (201). 400 when the data is invalid or the "
                    + "administrator's email is not in one of the domains, 403 for other roles and 409 when the "
                    + "name, a domain or the email is already registered; then nothing is created."
    )
    @PostMapping(
            value = "/onboardings",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<InstitutionResource> onboard(
            @Valid @RequestBody OnboardInstitutionResource resource
    ) {
        var institution = institutionOnboardingService.handle(
                new OnboardInstitutionCommand(
                        resource.name(),
                        resource.domains(),
                        resource.adminEmail(),
                        currentUserService.requireAuthenticatedUserId()
                )
        );

        return ResponseEntity
                .created(Locations.of("/api/v1/iam/institutions/{id}", institution.getId()))
                .body(
                        InstitutionResourceFromEntityAssembler
                                .toResourceFromEntity(institution)
                );
    }

    @Operation(
            operationId = "listInstitutions",
            summary = "List the institutions of the platform",
            description = "Platform administrators only (403 for other roles). Every institution by name, with its "
                    + "domains and first administrator (200). search looks in the name, the domains and the first "
                    + "administrator; status is ONBOARDING (no administrator accepted yet), ACTIVE or INACTIVE."
    )
    @GetMapping
    public ResponseEntity<List<InstitutionDirectoryResource>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) InstitutionStatus status
    ) {
        return ResponseEntity.ok(
                institutionQueryService.handle(
                                new GetInstitutionDirectoryQuery(search, status)
                        ).stream()
                        .map(InstitutionDirectoryResource::from)
                        .toList()
        );
    }

    @Operation(
            operationId = "updateInstitution",
            summary = "Rename, activate or deactivate an institution",
            description = "Platform administrators only. Changes the fields sent and returns the institution (200); "
                    + "400 for invalid data or an unknown institution, 403 for other roles and 409 when the name "
                    + "is already registered. The users of an inactive institution lose access."
    )
    @PatchMapping(
            value = "/{institutionId}",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<InstitutionResource> update(
            @PathVariable Long institutionId,
            @Valid @RequestBody UpdateInstitutionResource resource
    ) {
        var institution = institutionCommandService.handle(
                new UpdateInstitutionCommand(
                        institutionId,
                        resource.name(),
                        resource.active(),
                        currentUserService.requireAuthenticatedUserId()
                )
        );

        return ResponseEntity.ok(
                InstitutionResourceFromEntityAssembler
                        .toResourceFromEntity(institution)
        );
    }

    @Operation(
            operationId = "getInstitution",
            summary = "Get an institution",
            description = "Users of the institution and platform administrators. Returns the institution (200); "
                    + "403 for users of another institution and 404 when it does not exist."
    )
    @GetMapping("/{institutionId}")
    public ResponseEntity<InstitutionResource> getById(
            @PathVariable Long institutionId
    ) {
        var institution = institutionQueryService.handle(
                new GetInstitutionByIdQuery(institutionId)
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Institution not found."
        ));

        return ResponseEntity.ok(
                InstitutionResourceFromEntityAssembler
                        .toResourceFromEntity(institution)
        );
    }

    @Operation(
            operationId = "addInstitutionDomain",
            summary = "Add an email domain to an institution",
            description = "Administrators of the institution and platform administrators. Registers the domain, "
                    + "which a platform administrator must then verify (201); 400 for invalid data or an "
                    + "unknown institution, 403 for other users and 409 when the institution is inactive or "
                    + "the domain is already registered."
    )
    @PostMapping(
            value = "/{institutionId}/domains",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<InstitutionDomainResource> addDomain(
            @PathVariable Long institutionId,
            @Valid @RequestBody AddInstitutionDomainResource resource
    ) {
        Long actorId = currentUserService.requireAuthenticatedUserId();

        var domain = institutionCommandService.handle(
                new AddInstitutionDomainCommand(
                        institutionId,
                        resource.domain(),
                        actorId
                )
        );

        return ResponseEntity
                .created(Locations.of("/api/v1/iam/institutions/{institutionId}/domains/{domainId}",
                        domain.getInstitutionId(), domain.getId()))
                .body(
                        InstitutionDomainResourceFromEntityAssembler
                                .toResourceFromEntity(domain)
                );
    }

    @Operation(
            operationId = "listInstitutionDomains",
            summary = "List the email domains of an institution",
            description = "Administrators of the institution and platform administrators. Returns the domains "
                    + "of the institution, without the retired ones (200); 403 for other users."
    )
    @GetMapping("/{institutionId}/domains")
    public ResponseEntity<List<InstitutionDomainResource>> getDomains(
            @PathVariable Long institutionId
    ) {
        var domains = institutionQueryService.handle(
                new GetInstitutionDomainsQuery(institutionId)
        );

        var resources = domains.stream()
                .map(
                        InstitutionDomainResourceFromEntityAssembler
                                ::toResourceFromEntity
                )
                .toList();

        return ResponseEntity.ok(resources);
    }

    @Operation(
            operationId = "listInstitutionUsers",
            summary = "List the users of an institution",
            description = "Administrators of the institution and platform administrators. Returns the users of "
                    + "the institution (200); 403 for other users."
    )
    @GetMapping("/{institutionId}/users")
    public ResponseEntity<List<UserResource>> getUsers(
            @PathVariable Long institutionId
    ) {
        var users = userQueryService.handle(
                new GetUsersByInstitutionQuery(institutionId)
        );

        var resources = users.stream()
                .map(
                        UserResourceFromEntityAssembler
                                ::toResourceFromEntity
                )
                .toList();

        return ResponseEntity.ok(resources);
    }

    @Operation(
            operationId = "verifyInstitutionDomain",
            summary = "Verify or retire an email domain of an institution",
            description = "Send {\"status\": \"VERIFIED\"} or {\"status\": \"RETIRED\"}; any other status is "
                    + "400. VERIFIED: platform administrators only; returns the verified domain (200), 403 for "
                    + "other roles and 409 when the institution is inactive or another institution already "
                    + "verified the domain. RETIRED: administrators of the institution and platform "
                    + "administrators; retires the domain (204): it leaves the list of domains, enables no "
                    + "new registration or invitation and can be claimed again, while the accounts already "
                    + "verified on it keep signing in; 403 for other users. Both answer 404 when the domain "
                    + "does not belong to the institution or is already retired.",
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Domain verified",
                            content = @Content(schema = @Schema(implementation = InstitutionDomainResource.class))
                    ),
                    @ApiResponse(responseCode = "204", description = "Domain retired")
            }
    )
    @PatchMapping(
            value = "/{institutionId}/domains/{domainId}",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<InstitutionDomainResource> updateDomain(
            @PathVariable Long institutionId,
            @PathVariable Long domainId,
            @Valid @RequestBody UpdateInstitutionDomainResource resource
    ) {
        boolean ofThisInstitution = institutionQueryService.handle(
                new GetInstitutionDomainsQuery(institutionId)
        ).stream().anyMatch(domain -> domain.getId().equals(domainId));

        if (!ofThisInstitution) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Institution domain not found."
            );
        }

        Long actorId = currentUserService.requireAuthenticatedUserId();

        if (resource.retires()) {
            institutionCommandService.handle(
                    new RetireInstitutionDomainCommand(
                            institutionId,
                            domainId,
                            actorId
                    )
            );

            return ResponseEntity.noContent().build();
        }

        var domain = institutionCommandService.handle(
                new VerifyInstitutionDomainCommand(
                        domainId,
                        actorId
                )
        );

        return ResponseEntity.ok(
                InstitutionDomainResourceFromEntityAssembler
                        .toResourceFromEntity(domain)
        );
    }
}
