package com.upc.quadrapp.notifications.domain.services;

import com.upc.quadrapp.notifications.domain.model.aggregates.AlertSubscription;
import com.upc.quadrapp.notifications.domain.model.commands.CreateAlertSubscriptionCommand;
import com.upc.quadrapp.notifications.domain.model.commands.DeleteAlertSubscriptionCommand;

public interface AlertSubscriptionCommandService {

    AlertSubscription handle(CreateAlertSubscriptionCommand command);


    void handle(DeleteAlertSubscriptionCommand command);
}
