package com.upc.quadrapp.notifications.interfaces.rest;

import com.upc.quadrapp.notifications.domain.model.commands.CreateAlertSubscriptionCommand;
import com.upc.quadrapp.notifications.domain.model.commands.DeleteAlertSubscriptionCommand;
import com.upc.quadrapp.notifications.domain.model.valueobjects.InvalidAlertSubscriptionException;
import com.upc.quadrapp.notifications.domain.services.AlertSubscriptionCommandService;
import com.upc.quadrapp.notifications.domain.services.AlertSubscriptionQueryService;
import com.upc.quadrapp.notifications.interfaces.rest.resources.AlertSubscriptionResource;
import com.upc.quadrapp.notifications.interfaces.rest.resources.CreateAlertSubscriptionResource;
import com.upc.quadrapp.notifications.interfaces.rest.transform.WeeklyTimeSlotFromResourceAssembler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping(value = "/api/v1/notification-subscriptions", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Notifications", description = "Alert subscriptions, preferences and device tokens")
public class AlertSubscriptionsController {

    private final AlertSubscriptionCommandService commands;
    private final AlertSubscriptionQueryService queries;

    public AlertSubscriptionsController(AlertSubscriptionCommandService commands, AlertSubscriptionQueryService queries) {
        this.commands = commands;
        this.queries = queries;
    }

    @Operation(operationId = "listAlertSubscriptions", summary = "List my alert subscriptions",
            description = "Every subscription of the authenticated user, active and inactive (TS12, US33).")
    @GetMapping
    public ResponseEntity<List<AlertSubscriptionResource>> list() {
        return ResponseEntity.ok(queries.findMine().stream().map(AlertSubscriptionResource::from).toList());
    }

    @Operation(operationId = "createAlertSubscription", summary = "Subscribe to the alerts of a parking lot",
            description = "Body: lotId, days (ISO weekdays 1-7), from and to (HH:mm, Lima time, to after from). "
                    + "201 with the subscription and its Location; 400 with errors per field; 404 for a parking "
                    + "lot of another institution; 409 with errors.slot when an identical active subscription "
                    + "exists. A subscription is not edited: delete it and create it again.")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AlertSubscriptionResource> create(@RequestBody CreateAlertSubscriptionResource resource) {
        if (resource.lotId() == null || resource.lotId() <= 0) {
            throw new InvalidAlertSubscriptionException("lotId", "lotId is required.");
        }
        var slot = WeeklyTimeSlotFromResourceAssembler.toValueObject(resource);
        var subscription = commands.handle(new CreateAlertSubscriptionCommand(resource.lotId(), slot));
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{subscriptionId}")
                .buildAndExpand(subscription.getId())
                .toUri();
        return ResponseEntity.created(location).body(AlertSubscriptionResource.from(subscription));
    }

    @Operation(operationId = "deleteAlertSubscription", summary = "Delete an alert subscription",
            description = "Permanent; the other subscriptions do not change. 204, also when it no longer exists.")
    @DeleteMapping("/{subscriptionId}")
    public ResponseEntity<Void> delete(@PathVariable Long subscriptionId) {
        commands.handle(new DeleteAlertSubscriptionCommand(subscriptionId));
        return ResponseEntity.noContent().build();
    }
}
