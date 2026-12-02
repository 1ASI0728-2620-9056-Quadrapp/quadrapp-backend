package com.upc.quadrapp.notifications.application.internal.commandservices;

import com.upc.quadrapp.notifications.application.internal.outboundservices.acl.NotificationsIdentityPort;
import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.DeviceTokenPersistencePort;
import com.upc.quadrapp.notifications.domain.model.aggregates.DeviceToken;
import com.upc.quadrapp.notifications.domain.model.commands.RegisterDeviceTokenCommand;
import com.upc.quadrapp.notifications.domain.model.commands.UnregisterDeviceTokenCommand;
import com.upc.quadrapp.notifications.domain.services.DeviceTokenCommandService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
public class DeviceTokenCommandServiceImpl implements DeviceTokenCommandService {

    private final DeviceTokenPersistencePort tokens;
    private final NotificationsIdentityPort identity;
    private final Clock clock;

    public DeviceTokenCommandServiceImpl(DeviceTokenPersistencePort tokens, NotificationsIdentityPort identity,
                                         @Qualifier("notificationsClock") Clock clock) {
        this.tokens = tokens;
        this.identity = identity;
        this.clock = clock;
    }

    /** Idempotent; a token registered by another user moves to the current one (shared phone). */
    @Override
    @Transactional
    public void handle(RegisterDeviceTokenCommand command) {
        Long userId = identity.currentUser().userId();
        var now = clock.instant();
        var token = tokens.findByToken(command.token())
                .map(existing -> {
                    existing.reassign(userId, command.platform(), now);
                    return existing;
                })
                .orElseGet(() -> DeviceToken.register(command.token(), userId, command.platform(), now));
        tokens.save(token);
    }

    @Override
    @Transactional
    public void handle(UnregisterDeviceTokenCommand command) {
        if (command.token() == null || command.token().isBlank()) {
            throw new IllegalArgumentException("token is required.");
        }
        tokens.deleteByToken(command.token());
    }
}
