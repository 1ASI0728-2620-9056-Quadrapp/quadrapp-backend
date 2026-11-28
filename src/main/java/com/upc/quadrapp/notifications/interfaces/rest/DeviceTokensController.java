package com.upc.quadrapp.notifications.interfaces.rest;

import com.upc.quadrapp.notifications.domain.model.commands.RegisterDeviceTokenCommand;
import com.upc.quadrapp.notifications.domain.model.commands.UnregisterDeviceTokenCommand;
import com.upc.quadrapp.notifications.domain.services.DeviceTokenCommandService;
import com.upc.quadrapp.notifications.interfaces.rest.resources.RegisterDeviceTokenResource;
import com.upc.quadrapp.notifications.interfaces.rest.resources.UnregisterDeviceTokenResource;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/api/v1/device-tokens", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Notifications", description = "Alert subscriptions, preferences and device tokens")
public class DeviceTokensController {

    private final DeviceTokenCommandService tokens;

    public DeviceTokensController(DeviceTokenCommandService tokens) {
        this.tokens = tokens;
    }

    @Operation(operationId = "registerDeviceToken", summary = "Register the push token of this device",
            description = "Body: { token, platform: ANDROID | IOS | WEB }. 204; idempotent. A token of another "
                    + "user moves to the current one (shared phone).")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> register(@Valid @RequestBody RegisterDeviceTokenResource resource) {
        tokens.handle(new RegisterDeviceTokenCommand(resource.token(), resource.platform()));
        return ResponseEntity.noContent().build();
    }

    @Operation(operationId = "unregisterDeviceToken", summary = "Unregister a push token",
            description = "Public (no session needed), so the app can retry after signing out. Body: { token }. "
                    + "204; idempotent, an unknown token is already unregistered.")
    @PostMapping(value = "/unregister", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> unregister(@Valid @RequestBody UnregisterDeviceTokenResource resource) {
        tokens.handle(new UnregisterDeviceTokenCommand(resource.token()));
        return ResponseEntity.noContent().build();
    }
}
