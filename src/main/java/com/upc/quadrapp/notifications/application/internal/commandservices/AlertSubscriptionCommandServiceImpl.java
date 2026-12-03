package com.upc.quadrapp.notifications.application.internal.commandservices;

import com.upc.quadrapp.notifications.application.internal.outboundservices.acl.NotificationsIdentityPort;
import com.upc.quadrapp.notifications.application.internal.outboundservices.acl.ParkingLotDirectoryPort;
import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.AlertSubscriptionPersistencePort;
import com.upc.quadrapp.notifications.domain.model.aggregates.AlertSubscription;
import com.upc.quadrapp.notifications.domain.model.commands.CreateAlertSubscriptionCommand;
import com.upc.quadrapp.notifications.domain.model.commands.DeleteAlertSubscriptionCommand;
import com.upc.quadrapp.notifications.domain.model.commands.SetAlertSubscriptionActiveCommand;
import com.upc.quadrapp.notifications.domain.model.exceptions.DuplicateAlertSubscriptionException;
import com.upc.quadrapp.notifications.domain.model.exceptions.NotificationNotFoundException;
import com.upc.quadrapp.notifications.domain.services.AlertSubscriptionCommandService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/** Subscriptions of the authenticated user; another user's subscription reads as missing. */
@Service
public class AlertSubscriptionCommandServiceImpl implements AlertSubscriptionCommandService {

    private final AlertSubscriptionPersistencePort subscriptions;
    private final NotificationsIdentityPort identity;
    private final ParkingLotDirectoryPort parkingLots;
    private final Clock clock;

    public AlertSubscriptionCommandServiceImpl(
            AlertSubscriptionPersistencePort subscriptions,
            NotificationsIdentityPort identity,
            ParkingLotDirectoryPort parkingLots,
            @Qualifier("notificationsClock") Clock clock
    ) {
        this.subscriptions = subscriptions;
        this.identity = identity;
        this.parkingLots = parkingLots;
        this.clock = clock;
    }

    @Override
    @Transactional
    public AlertSubscription handle(CreateAlertSubscriptionCommand command) {
        var user = identity.currentUser();
        Long institutionId = parkingLots.readableParkingLotInstitution(command.parkingLotId())
                .orElseThrow(() -> new NotificationNotFoundException("Parking lot not found."));
        var subscription = AlertSubscription.create(user.userId(), institutionId, command.parkingLotId(),
                command.slot(), clock.instant());
        requireNoActiveDuplicate(subscription);
        return subscriptions.save(subscription);
    }

    @Override
    @Transactional
    public AlertSubscription handle(SetAlertSubscriptionActiveCommand command) {
        var subscription = mine(command.subscriptionId());
        if (command.active() && !subscription.isActive()) {
            requireNoActiveDuplicate(subscription);
        }
        subscription.setActive(command.active(), clock.instant());
        return subscriptions.save(subscription);
    }

    @Override
    @Transactional
    public void handle(DeleteAlertSubscriptionCommand command) {
        subscriptions.findByIdAndUserId(command.subscriptionId(), identity.currentUser().userId())
                .ifPresent(subscription -> subscriptions.delete(subscription.getId()));
    }

    private AlertSubscription mine(Long subscriptionId) {
        return subscriptions.findByIdAndUserId(subscriptionId, identity.currentUser().userId())
                .orElseThrow(() -> new NotificationNotFoundException("Subscription not found."));
    }

    private void requireNoActiveDuplicate(AlertSubscription candidate) {
        boolean duplicate = subscriptions.findByUserId(candidate.getUserId()).stream()
                .filter(AlertSubscription::isActive)
                .filter(existing -> !existing.getId().equals(candidate.getId()))
                .anyMatch(existing -> existing.hasSameSlotAs(candidate));
        if (duplicate) {
            throw new DuplicateAlertSubscriptionException();
        }
    }
}
