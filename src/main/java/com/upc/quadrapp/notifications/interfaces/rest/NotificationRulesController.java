package com.upc.quadrapp.notifications.interfaces.rest;

import com.upc.quadrapp.notifications.domain.model.commands.ReplaceNotificationRulesCommand;
import com.upc.quadrapp.notifications.domain.model.valueobjects.InvalidNotificationRuleException;
import com.upc.quadrapp.notifications.domain.model.valueobjects.StaffAlertType;
import com.upc.quadrapp.notifications.domain.services.NotificationRuleService;
import com.upc.quadrapp.notifications.interfaces.rest.resources.NotificationRulesResource;
import com.upc.quadrapp.notifications.interfaces.rest.resources.ReplaceNotificationRulesResource;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping(value = "/api/v1/parking-lots/{parkingLotId}/notification-rules", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Notifications", description = "Alert subscriptions, preferences and device tokens")
public class NotificationRulesController {

    private final NotificationRuleService rules;

    public NotificationRulesController(NotificationRuleService rules) {
        this.rules = rules;
    }

    @Operation(operationId = "getNotificationRules", summary = "Get the staff alert rules of a parking lot",
            description = "ADMIN of the institution (403 for other roles; US40). One rule per staff alert type "
                    + "(LIMITED_AVAILABILITY, STALE_DATA): enabled and minIntervalMinutes; a type nobody configured "
                    + "is on with no minimum interval (200). 404 for a parking lot of another institution.")
    @GetMapping
    public ResponseEntity<NotificationRulesResource> get(@PathVariable Long parkingLotId) {
        return ResponseEntity.ok(NotificationRulesResource.from(parkingLotId, rules.getRules(parkingLotId)));
    }

    @Operation(operationId = "replaceNotificationRules", summary = "Replace the staff alert rules of a parking lot",
            description = "ADMIN of the institution (403 for other roles; US40). Body: { rules: [{ alertType, enabled, "
                    + "minIntervalMinutes (0 to 1440) }] }, at most one rule per type; a type left out goes back to "
                    + "the default. 200 with every rule; 400 with errors per field; 404 for a parking lot of "
                    + "another institution. The low availability threshold is an operating setting of the "
                    + "parking lot.")
    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<NotificationRulesResource> replace(@PathVariable Long parkingLotId,
                                                             @RequestBody ReplaceNotificationRulesResource resource) {
        if (resource.rules() == null) {
            throw new InvalidNotificationRuleException("rules", "rules is required.");
        }
        List<ReplaceNotificationRulesCommand.Setting> settings = resource.rules().stream()
                .map(NotificationRulesController::toSetting)
                .toList();
        var saved = rules.handle(new ReplaceNotificationRulesCommand(parkingLotId, settings));
        return ResponseEntity.ok(NotificationRulesResource.from(parkingLotId, saved));
    }

    private static ReplaceNotificationRulesCommand.Setting toSetting(ReplaceNotificationRulesResource.Rule rule) {
        if (rule == null || rule.alertType() == null) {
            throw new InvalidNotificationRuleException("alertType", "alertType is required.");
        }
        StaffAlertType type = Arrays.stream(StaffAlertType.values())
                .filter(candidate -> candidate.name().equals(rule.alertType()))
                .findFirst()
                .orElseThrow(() -> new InvalidNotificationRuleException("alertType",
                        "alertType must be one of " + Arrays.toString(StaffAlertType.values()) + "."));
        if (rule.enabled() == null) {
            throw new InvalidNotificationRuleException("enabled", "enabled is required.");
        }
        if (rule.minIntervalMinutes() == null) {
            throw new InvalidNotificationRuleException("minIntervalMinutes", "minIntervalMinutes is required.");
        }
        return new ReplaceNotificationRulesCommand.Setting(type, rule.enabled(), rule.minIntervalMinutes());
    }
}
