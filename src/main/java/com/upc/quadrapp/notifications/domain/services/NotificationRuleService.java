package com.upc.quadrapp.notifications.domain.services;

import com.upc.quadrapp.notifications.domain.model.aggregates.NotificationRule;
import com.upc.quadrapp.notifications.domain.model.commands.ReplaceNotificationRulesCommand;

import java.util.List;

/**
 * Notification rules of a parking lot (US40), for the ADMIN of its institution only: 403 for other
 * roles and 404 for a parking lot of another institution. Both return one rule per staff alert
 * type, in the order of {@code StaffAlertType}.
 */
public interface NotificationRuleService {

    List<NotificationRule> getRules(Long parkingLotId);

    List<NotificationRule> handle(ReplaceNotificationRulesCommand command);
}
