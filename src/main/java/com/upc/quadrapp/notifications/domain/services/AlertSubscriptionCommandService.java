package com.upc.quadrapp.notifications.domain.services;

import com.upc.quadrapp.notifications.domain.model.aggregates.AlertSubscription;
import com.upc.quadrapp.notifications.domain.model.commands.CreateAlertSubscriptionCommand;
import com.upc.quadrapp.notifications.domain.model.commands.DeleteAlertSubscriptionCommand;
import com.upc.quadrapp.notifications.domain.model.commands.SetAlertSubscriptionActiveCommand;

public interface AlertSubscriptionCommandService {

    AlertSubscription handle(CreateAlertSubscriptionCommand command);

    AlertSubscription handle(SetAlertSubscriptionActiveCommand command);

    void handle(DeleteAlertSubscriptionCommand command);
}
