package com.upc.quadrapp.notifications.application.internal.queryservices;

import com.upc.quadrapp.notifications.application.internal.outboundservices.acl.NotificationsIdentityPort;
import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.AlertSubscriptionPersistencePort;
import com.upc.quadrapp.notifications.domain.model.aggregates.AlertSubscription;
import com.upc.quadrapp.notifications.domain.services.AlertSubscriptionQueryService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AlertSubscriptionQueryServiceImpl implements AlertSubscriptionQueryService {

    private final AlertSubscriptionPersistencePort subscriptions;
    private final NotificationsIdentityPort identity;

    public AlertSubscriptionQueryServiceImpl(AlertSubscriptionPersistencePort subscriptions,
                                             NotificationsIdentityPort identity) {
        this.subscriptions = subscriptions;
        this.identity = identity;
    }

    @Override
    public List<AlertSubscription> findMine() {
        return subscriptions.findByUserId(identity.currentUser().userId());
    }
}
