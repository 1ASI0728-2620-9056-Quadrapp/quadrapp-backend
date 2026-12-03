package com.upc.quadrapp.iam.interfaces.rest;

import com.upc.quadrapp.iam.application.internal.outboundservices.security.CurrentUserService;

import com.upc.quadrapp.iam.domain.model.commands.ChangeUserRoleCommand;
import com.upc.quadrapp.iam.domain.model.queries.GetUserByEmailQuery;
import com.upc.quadrapp.iam.domain.model.queries.GetUserByIdQuery;
import com.upc.quadrapp.iam.domain.model.valueobjects.Roles;
import com.upc.quadrapp.iam.domain.services.UserCommandService;
import com.upc.quadrapp.iam.domain.services.UserQueryService;

import com.upc.quadrapp.iam.interfaces.rest.resources.UpdateUserResource;
import com.upc.quadrapp.iam.interfaces.rest.resources.UserResource;
import com.upc.quadrapp.iam.interfaces.rest.transform.UserResourceFromEntityAssembler;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/iam/users", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Users", description = "Institutional user queries and role changes")
public class UsersController {

    private final UserQueryService userQueryService;
    private final UserCommandService userCommandService;
    private final CurrentUserService currentUserService;

    @Operation(
            operationId = "getCurrentUser",
            summary = "Get the signed-in user",
            description = "Any authenticated user. Returns the user that owns the access token (200); 403 when "
                    + "the user or its institution is not active."
    )
    @GetMapping("/me")
    public ResponseEntity<UserResource> getCurrentUser() {

        Long userId = currentUserService.requireAuthenticatedUserId();

        var user = userQueryService.handle(
                new GetUserByIdQuery(userId)
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "User not found."
        ));

        return ResponseEntity.ok(
                UserResourceFromEntityAssembler.toResourceFromEntity(user)
        );
    }

    @Operation(
            operationId = "getUser",
            summary = "Get a user",
            description = "The user itself, administrators of its institution and platform administrators. "
                    + "Returns the user (200); 403 for other users of the same institution and 404 when it "
                    + "does not exist or belongs to another institution."
    )
    @GetMapping("/{userId:\\d+}")
    public ResponseEntity<UserResource> getById(
            @PathVariable Long userId
    ) {
        var user = userQueryService.handle(
                new GetUserByIdQuery(userId)
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "User not found."
        ));

        return ResponseEntity.ok(
                UserResourceFromEntityAssembler.toResourceFromEntity(user)
        );
    }

    @Operation(
            operationId = "findUserByEmail",
            summary = "Find a user by email",
            description = "Any user for its own email; administrators and platform administrators for any "
                    + "email. The email filter is required. Returns the user (200); 400 for a missing or "
                    + "invalid email, 403 for other users and 404 when there is none or it belongs to "
                    + "another institution."
    )
    @GetMapping
    public ResponseEntity<UserResource> getByEmail(
            @RequestParam String email
    ) {
        var user = userQueryService.handle(
                new GetUserByEmailQuery(email)
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "User not found."
        ));

        return ResponseEntity.ok(
                UserResourceFromEntityAssembler.toResourceFromEntity(user)
        );
    }

    @Operation(
            operationId = "updateUser",
            summary = "Change the role of a user",
            description = "Administrators of the user's institution and platform administrators. Send "
                    + "{\"role\": \"ADMIN\"} or {\"role\": \"OPERATOR\"}; the open sessions of the user are "
                    + "revoked, so its next sign-in carries the new role. Returns the user (200); 400 for "
                    + "another role or a platform administrator, 403 for other roles, 404 when the user does "
                    + "not exist or belongs to another institution and 409 when the user is not active."
    )
    @PatchMapping(
            value = "/{userId:\\d+}",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<UserResource> update(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateUserResource resource
    ) {
        userQueryService.handle(
                new GetUserByIdQuery(userId)
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "User not found."
        ));

        var user = userCommandService.handle(
                new ChangeUserRoleCommand(
                        userId,
                        Roles.valueOf(resource.role())
                )
        );

        return ResponseEntity.ok(
                UserResourceFromEntityAssembler.toResourceFromEntity(user)
        );
    }
}
