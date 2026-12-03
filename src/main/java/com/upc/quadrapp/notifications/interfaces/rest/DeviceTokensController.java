package com.upc.quadrapp.notifications.interfaces.rest;

import com.upc.quadrapp.notifications.domain.model.commands.RegisterDeviceTokenCommand;
import com.upc.quadrapp.notifications.domain.model.commands.UnregisterDeviceTokenCommand;
import com.upc.quadrapp.notifications.domain.services.DeviceTokenCommandService;
import com.upc.quadrapp.notifications.interfaces.rest.resources.RegisterDeviceTokenResource;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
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

    @Operation(operationId = "deleteDeviceToken", summary = "Delete a push token",
            description = "Public (no session needed): the token itself is the device secret, so the app can "
                    + "delete it after signing out. 204; idempotent, an unknown token is already deleted.")
    @DeleteMapping("/{token}")
    public ResponseEntity<Void> delete(@PathVariable String token) {
        tokens.handle(new UnregisterDeviceTokenCommand(token));
        return ResponseEntity.noContent().build();
    }
}
