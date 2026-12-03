package com.upc.quadrapp.notifications.domain.services;

import com.upc.quadrapp.notifications.domain.model.aggregates.AlertSubscription;

import java.util.List;

public interface AlertSubscriptionQueryService {

    /** Every subscription of the authenticated user, active and inactive. */
    List<AlertSubscription> findMine();
}
