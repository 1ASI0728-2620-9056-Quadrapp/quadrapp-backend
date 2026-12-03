package com.upc.quadrapp.notifications.application.internal.commandservices;

import com.upc.quadrapp.notifications.application.internal.outboundservices.acl.NotificationsIdentityPort;
import com.upc.quadrapp.notifications.application.internal.outboundservices.acl.ParkingLotDirectoryPort;
import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.NotificationRulePersistencePort;
import com.upc.quadrapp.notifications.domain.model.aggregates.NotificationRule;
import com.upc.quadrapp.notifications.domain.model.commands.ReplaceNotificationRulesCommand;
import com.upc.quadrapp.notifications.domain.model.exceptions.NotificationNotFoundException;
import com.upc.quadrapp.notifications.domain.model.valueobjects.InvalidNotificationRuleException;
import com.upc.quadrapp.notifications.domain.model.valueobjects.StaffAlertType;
import com.upc.quadrapp.notifications.domain.services.NotificationRuleService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Rules of the staff alerts of a parking lot (US40). Only the rows somebody configured are stored;
 * reads fill the other types with the defaults.
 */
@Service
public class NotificationRuleServiceImpl implements NotificationRuleService {

    private static final String ADMIN = "ADMIN";

    private final NotificationRulePersistencePort rules;
    private final NotificationsIdentityPort identity;
    private final ParkingLotDirectoryPort parkingLots;

    public NotificationRuleServiceImpl(NotificationRulePersistencePort rules, NotificationsIdentityPort identity,
                                       ParkingLotDirectoryPort parkingLots) {
        this.rules = rules;
        this.identity = identity;
        this.parkingLots = parkingLots;
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationRule> getRules(Long parkingLotId) {
        Long institutionId = requireAdministeredLot(parkingLotId);
        return complete(parkingLotId, institutionId, rules.findByParkingLotId(parkingLotId));
    }

    @Override
    @Transactional
    public List<NotificationRule> handle(ReplaceNotificationRulesCommand command) {
        Long institutionId = requireAdministeredLot(command.parkingLotId());
        Map<StaffAlertType, NotificationRule> configured = new EnumMap<>(StaffAlertType.class);
        for (var setting : command.rules()) {
            var rule = new NotificationRule(command.parkingLotId(), institutionId, setting.alertType(),
                    setting.enabled(), setting.minIntervalMinutes());
            if (configured.put(rule.alertType(), rule) != null) {
                throw new InvalidNotificationRuleException("alertType",
                        "alertType " + rule.alertType() + " appears more than once.");
            }
        }
        List<NotificationRule> saved = List.copyOf(configured.values());
        rules.replace(command.parkingLotId(), saved);
        return complete(command.parkingLotId(), institutionId, saved);
    }

    /** The institution of the parking lot; 403 unless the user is an ADMIN, 404 if it is not theirs. */
    private Long requireAdministeredLot(Long parkingLotId) {
        if (!ADMIN.equals(identity.currentUser().role())) {
            throw new AccessDeniedException("Only the administrator configures the notification rules.");
        }
        return parkingLots.readableParkingLotInstitution(parkingLotId)
                .orElseThrow(() -> new NotificationNotFoundException("Parking lot not found."));
    }

    private static List<NotificationRule> complete(Long parkingLotId, Long institutionId, List<NotificationRule> saved) {
        Map<StaffAlertType, NotificationRule> byType = new EnumMap<>(StaffAlertType.class);
        saved.forEach(rule -> byType.put(rule.alertType(), rule));
        return Arrays.stream(StaffAlertType.values())
                .map(type -> byType.getOrDefault(type, NotificationRule.defaults(parkingLotId, institutionId, type)))
                .toList();
    }
}
