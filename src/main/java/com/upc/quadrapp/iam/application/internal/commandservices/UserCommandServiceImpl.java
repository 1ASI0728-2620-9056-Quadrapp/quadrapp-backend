package com.upc.quadrapp.iam.application.internal.commandservices;

import com.upc.quadrapp.iam.domain.model.exceptions.IamConflictException;
import com.upc.quadrapp.iam.application.internal.outboundservices.hashing.TokenHashingService;
import com.upc.quadrapp.iam.application.internal.outboundservices.mail.InvitationDeliveryService;
import com.upc.quadrapp.iam.application.internal.outboundservices.persistence.InstitutionDomainPersistencePort;
import com.upc.quadrapp.iam.application.internal.outboundservices.persistence.InstitutionPersistencePort;
import com.upc.quadrapp.iam.application.internal.outboundservices.persistence.RefreshTokenPersistencePort;
import com.upc.quadrapp.iam.application.internal.outboundservices.persistence.UserPersistencePort;
import com.upc.quadrapp.iam.application.internal.outboundservices.tokens.SecureTokenGenerator;
import com.upc.quadrapp.iam.domain.model.aggregates.User;
import com.upc.quadrapp.iam.domain.model.commands.AcceptInvitationCommand;
import com.upc.quadrapp.iam.domain.model.commands.InviteUserCommand;
import com.upc.quadrapp.iam.domain.model.commands.ChangeUserRoleCommand;
import com.upc.quadrapp.iam.domain.model.valueobjects.EmailAddress;
import com.upc.quadrapp.iam.domain.model.valueobjects.UserStatus;
import com.upc.quadrapp.iam.domain.services.UserCommandService;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.Optional;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class UserCommandServiceImpl implements UserCommandService {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(UserCommandServiceImpl.class);

    private final UserPersistencePort userPersistencePort;
    private final InstitutionPersistencePort institutionPersistencePort;
    private final InstitutionDomainPersistencePort institutionDomainPersistencePort;
    private final RefreshTokenPersistencePort refreshTokenPersistencePort;

    private final IamAuthorizationService authorizationService;
    private final SecureTokenGenerator secureTokenGenerator;
    private final TokenHashingService tokenHashingService;
    private final InvitationDeliveryService invitationDeliveryService;

    @Value("${quadrapp.iam.invitation-expiration-hours:48}")
    private long invitationExpirationHours;

    @Override
    @Transactional
    public User handle(InviteUserCommand command) {
        var actor = authorizationService.requireActor(
                command.invitedByUserId()
        );

        authorizationService.requireInstitutionAdmin(
                actor,
                command.institutionId()
        );

        var institution = institutionPersistencePort
                .findById(command.institutionId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Institution not found."
                ));

        if (!institution.isActive()) {
            throw new IamConflictException(
                    "Institution is not active."
            );
        }

        EmailAddress email = new EmailAddress(command.email());

        Optional<User> pendingUser = userPersistencePort.findByEmail(email.value());

        // Only a pending invitation of this same institution can be renewed; any other existing
        // account keeps answering as an already registered email.
        if (pendingUser.isPresent() &&
                (pendingUser.get().getStatus() != UserStatus.INVITED ||
                        !command.institutionId().equals(pendingUser.get().getInstitutionId()))) {
            throw new IamConflictException(
                    "Email is already registered."
            );
        }

        var institutionalDomain = institutionDomainPersistencePort
                .findVerifiedByDomain(email.domain());

        if (institutionalDomain.isEmpty() &&
                !institutionDomainPersistencePort.existsByDomain(email.domain())) {
            throw new IllegalArgumentException(
                    "Email domain is not registered."
            );
        }

        if (institutionalDomain.isEmpty() ||
                !institutionalDomain.get().getInstitutionId()
                        .equals(command.institutionId())) {
            throw new IllegalArgumentException(
                    "Email domain is not verified for this institution."
            );
        }

        if (invitationExpirationHours <= 0) {
            throw new IllegalStateException(
                    "Invalid invitation expiration configuration."
            );
        }

        Instant now = Instant.now();

        String invitationToken = secureTokenGenerator.generate();

        String invitationHash = tokenHashingService.hash(
                "INVITATION",
                invitationToken
        );

        Instant invitationExpiresAt =
                now.plus(invitationExpirationHours, ChronoUnit.HOURS);

        User user;
        if (pendingUser.isPresent()) {
            user = pendingUser.get();
            user.reissueInvitation(
                    command.institutionId(),
                    command.role(),
                    invitationHash,
                    invitationExpiresAt,
                    now
            );
        } else {
            user = User.invite(
                    command.institutionId(),
                    actor.getId(),
                    email.value(),
                    command.role(),
                    invitationHash,
                    invitationExpiresAt,
                    now
            );
        }

        User savedUser = userPersistencePort.save(user);

        sendInvitationAfterCommit(
                savedUser.getEmail().value(),
                invitationToken
        );

        return savedUser;
    }

    @Override
    @Transactional
    public User handle(AcceptInvitationCommand command) {
        if (command.invitationToken() == null ||
                command.invitationToken().isBlank()) {
            throw new IllegalArgumentException(
                    "Invitation token is required."
            );
        }

        String invitationHash = tokenHashingService.hash(
                "INVITATION",
                command.invitationToken()
        );

        User user = userPersistencePort
                .findByInvitationTokenHash(invitationHash)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invalid invitation token."
                ));

        var institution = institutionPersistencePort
                .findById(user.getInstitutionId())
                .orElseThrow(() -> new IllegalStateException(
                        "Institution was not found."
                ));

        if (!institution.isActive()) {
            throw new IamConflictException(
                    "Institution is not active."
            );
        }

        var institutionalDomain = institutionDomainPersistencePort
                .findVerifiedByDomain(user.getEmail().domain());

        if (institutionalDomain.isEmpty() &&
                !institutionDomainPersistencePort.existsByDomain(user.getEmail().domain())) {
            throw new IamConflictException(
                    "Institutional domain was not found."
            );
        }

        if (institutionalDomain.isEmpty() ||
                !institutionalDomain.get().getInstitutionId()
                        .equals(user.getInstitutionId())) {
            throw new IamConflictException(
                    "Institutional domain is not verified."
            );
        }

        user.acceptInvitation(
                invitationHash,
                command.fullName(),
                Instant.now()
        );

        return userPersistencePort.save(user);
    }

    @Override
    @Transactional
    public User handle(ChangeUserRoleCommand command) {
        var actor = authorizationService.requireAuthenticatedUser();

        if (command.role() == null || !command.role().canBeInvited()) {
            throw new IllegalArgumentException(
                    "role: must be ADMIN or OPERATOR"
            );
        }

        User user = userPersistencePort
                .findById(command.userId())
                .filter(target -> authorizationService.canAccessInstitution(
                        actor, target.getInstitutionId()))
                .orElseThrow(() -> new IllegalArgumentException(
                        "User not found."
                ));

        authorizationService.requireInstitutionAdmin(
                actor,
                user.getInstitutionId()
        );

        Instant now = Instant.now();

        user.changeRole(command.role(), now);

        User saved = userPersistencePort.save(user);

        // The role travels in the access token, so the open sessions of the user are closed and
        // its next sign-in carries the new role.
        refreshTokenPersistencePort.revokeAllOfUser(saved.getId(), now);

        return saved;
    }

    private void sendInvitationAfterCommit(
            String email,
            String invitationToken
    ) {
        if (!TransactionSynchronizationManager
                .isActualTransactionActive()) {
            throw new IllegalStateException(
                    "An active transaction is required."
            );
        }

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {
                        try {
                            invitationDeliveryService.send(
                                    email,
                                    invitationToken
                            );
                        } catch (RuntimeException exception) {
                            LOGGER.error(
                                    "Invitation email delivery failed after commit.",
                                    exception
                            );
                        }
                    }
                }
        );
    }
}

