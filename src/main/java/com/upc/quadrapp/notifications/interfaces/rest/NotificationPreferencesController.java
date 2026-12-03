package com.upc.quadrapp.notifications.interfaces.rest;

import com.upc.quadrapp.notifications.domain.model.commands.UpdateNotificationPreferencesCommand;
import com.upc.quadrapp.notifications.domain.model.valueobjects.NotificationLocale;
import com.upc.quadrapp.notifications.domain.services.NotificationPreferencesService;
import com.upc.quadrapp.notifications.interfaces.rest.resources.NotificationPreferencesResource;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping(value = "/api/v1/notification-preferences", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Notifications", description = "Alert subscriptions, preferences and device tokens")
public class NotificationPreferencesController {

    private final NotificationPreferencesService preferences;

    public NotificationPreferencesController(NotificationPreferencesService preferences) {
        this.preferences = preferences;
    }

    @Operation(operationId = "getNotificationPreferences", summary = "Get my notification preferences",
            description = "The saved preferences, or the defaults (all on except campus events) in the user's language.")
    @GetMapping
    public ResponseEntity<NotificationPreferencesResource> get() {
        return ResponseEntity.ok(NotificationPreferencesResource.from(preferences.getMine()));
    }

    @Operation(operationId = "replaceNotificationPreferences", summary = "Replace my notification preferences",
            description = "Replaces every field (TS12, scenario 2); the new values apply to the next alerts. "
                    + "400 when a field is missing or locale is not en-US or es-419.")
    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<NotificationPreferencesResource> update(@Valid @RequestBody NotificationPreferencesResource resource) {
        var saved = preferences.handle(new UpdateNotificationPreferencesCommand(
                resource.pushEnabled(),
                resource.saturationAlerts(),
                resource.lowArrivalAlerts(),
                resource.staleDataAlerts(),
                resource.eventAlerts(),
                NotificationLocale.fromTag(resource.locale())
        ));
        return ResponseEntity.ok(NotificationPreferencesResource.from(saved));
    }
}
