package com.upc.quadrapp.parkingsensing.interfaces.rest;

import com.upc.quadrapp.parkingsensing.domain.model.commands.IssueGatewayKeyCommand;
import com.upc.quadrapp.parkingsensing.domain.model.commands.ReplaceDeviceCommand;
import com.upc.quadrapp.iam.interfaces.acl.IamContextFacade;

import com.upc.quadrapp.parkingsensing.domain.model.aggregates.Device;
import com.upc.quadrapp.parkingsensing.domain.model.queries.*;
import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.HardwareIdentifier;
import com.upc.quadrapp.parkingsensing.domain.services.DeviceCommandService;
import com.upc.quadrapp.parkingsensing.domain.services.DeviceQueryService;

import com.upc.quadrapp.parkingsensing.interfaces.rest.resources.*;
import com.upc.quadrapp.parkingsensing.interfaces.rest.transform.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Tag(name = "Devices", description = "Register, query, assign, and decommission IoT devices.")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/devices", produces = MediaType.APPLICATION_JSON_VALUE)
public class DeviceController {

    private final DeviceCommandService commands;
    private final DeviceQueryService queries;
    private final IamContextFacade iam;

    @Operation(
            operationId = "registerDevice",
            summary = "Register an IoT device",
            description = "Institution administrators, and platform administrators in any parking lot. Registers a device "
                    + "(201); 400 for invalid data or a gateway that is not active in the same parking lot, "
                    + "403 for other roles, 404 when the parking lot is not found and 409 when the hardware "
                    + "identifier is already registered."
    )
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<DeviceResource> register(
            @Valid @RequestBody RegisterDeviceResource resource
    ) {
        var actor = iam.getCurrentUser();

        if (actor == null || actor.userId() == null) {
            throw new AccessDeniedException(
                    "Authenticated user required."
            );
        }

        var created = commands.handle(
                DeviceCommandFromResourceAssembler.toCommand(
                        actor.institutionId() == null
                                ? queries.institutionOf(resource.parkingLotId())
                                : actor.institutionId(),
                        actor.userId(),
                        resource
                )
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        DeviceResourceFromEntityAssembler
                                .toResourceFromEntity(created)
                );
    }

    @Operation(
            operationId = "listDevices",
            summary = "List devices",
            description = "Any user of the institution. Filters by parkingLotId, by hardwareId (0 or 1 device) "
                    + "or by both, which then apply together; at least one filter is required. Returns the "
                    + "matching devices (200); 400 without filters or with an invalid filter."
    )
    @GetMapping
    public ResponseEntity<List<DeviceResource>> list(
            @RequestParam(required = false) @Positive Long parkingLotId,
            @RequestParam(required = false) String hardwareId
    ) {
        if (parkingLotId == null && hardwareId == null) {
            throw new IllegalArgumentException(
                    "parkingLotId or hardwareId is required."
            );
        }

        List<Device> devices;

        if (parkingLotId == null) {
            devices = queries.handle(
                    new GetDeviceByHardwareIdQuery(hardwareId)
            ).stream().toList();
        } else {
            var inParkingLot = queries.handle(
                    new GetDevicesByParkingLotQuery(
                            institutionScope(parkingLotId),
                            parkingLotId
                    )
            );

            devices = hardwareId == null
                    ? inParkingLot
                    : withHardwareId(inParkingLot, hardwareId);
        }

        return ResponseEntity.ok(
                devices.stream()
                        .map(
                                DeviceResourceFromEntityAssembler
                                        ::toResourceFromEntity
                        )
                        .toList()
        );
    }

    @Operation(
            operationId = "getDeviceHealth",
            summary = "Get the health of the devices of a parking lot",
            description = "ADMIN and OPERATOR of the institution, and platform administrators (403 for drivers). "
                    + "Returns status, battery and last report of every device, decommissioned ones included; a "
                    + "device silent for longer than its interval is UNREACHABLE (200). 404 for an unknown lot."
    )
    @GetMapping("/health")
    public ResponseEntity<DeviceHealthResource> health(
            @RequestParam @Positive Long parkingLotId
    ) {
        return ResponseEntity.ok(
                DeviceHealthResource.from(queries.handle(new GetDeviceHealthQuery(parkingLotId)))
        );
    }

    @Operation(
            operationId = "issueGatewayKey",
            summary = "Issue the HTTP key of a gateway",
            description = "Institution administrators and platform administrators. Returns a new key for the edge "
                    + "gateway (201). It is shown only once and replaces the previous one; 404 when the device does "
                    + "not exist and 409 when it is not an active gateway."
    )
    @PostMapping("/{deviceId}/gateway-keys")
    public ResponseEntity<GatewayKeyResource> issueGatewayKey(
            @PathVariable @Positive Long deviceId
    ) {
        var key = commands.handle(new IssueGatewayKeyCommand(deviceId));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new GatewayKeyResource(deviceId, key.value()));
    }

    @Operation(
            operationId = "replaceDevice",
            summary = "Replace a device by a new one",
            description = "Institution administrators and platform administrators. Retires the device and registers "
                    + "the new hardware id, which inherits its parking lot and its space or access; the sensors of a "
                    + "replaced gateway move to the new one, which needs its own key. Returns the new device (201); "
                    + "404 when the device does not exist and 409 when it is decommissioned or the hardware id exists."
    )
    @PostMapping(
            value = "/{deviceId}/replacements",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<DeviceResource> replace(
            @PathVariable @Positive Long deviceId,
            @Valid @RequestBody ReplaceDeviceResource resource
    ) {
        var created = commands.handle(
                new ReplaceDeviceCommand(
                        deviceId,
                        resource.hardwareId(),
                        resource.firmwareVersion(),
                        iam.getCurrentUser().userId()
                )
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(
                        DeviceResourceFromEntityAssembler
                                .toResourceFromEntity(created)
                );
    }

    @Operation(
            operationId = "getDevice",
            summary = "Get a device",
            description = "Any user of the institution that owns the device. Returns the device, decommissioned "
                    + "ones included (200); 403 for a device of another institution and 404 when it does "
                    + "not exist."
    )
    @GetMapping("/{deviceId}")
    public ResponseEntity<DeviceResource> getById(
            @PathVariable @Positive Long deviceId
    ) {
        var device = queries.handle(
                new GetDeviceByIdQuery(deviceId)
        ).orElseThrow(
                () -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Device not found."
                )
        );

        return ResponseEntity.ok(
                DeviceResourceFromEntityAssembler
                        .toResourceFromEntity(device)
        );
    }

    @Operation(
            operationId = "assignDevice",
            summary = "Assign a device to a space or an access",
            description = "Institution administrators. Assigns a SPACE_SENSOR to a parking space or a "
                    + "PASS_SENSOR to an access (200); 400 for invalid data, 403 for other roles, 404 when "
                    + "the device, space or access is not found and 409 when the space already has a sensor "
                    + "or the device type does not match."
    )
    @PutMapping(
            value = "/{deviceId}/assignment",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<DeviceResource> assign(
            @PathVariable @Positive Long deviceId,
            @Valid @RequestBody AssignDeviceResource resource
    ) {
        var updated = commands.handle(
                DeviceCommandFromResourceAssembler.toCommand(
                        deviceId,
                        resource
                )
        );

        return ResponseEntity.ok(
                DeviceResourceFromEntityAssembler
                        .toResourceFromEntity(updated)
        );
    }

    @Operation(
            operationId = "decommissionDevice",
            summary = "Decommission a device",
            description = "Institution administrators. Removes the device logically: it is decommissioned and "
                    + "can still be read with GET (200); 403 for other roles and 404 when it does not "
                    + "exist."
    )
    @DeleteMapping("/{deviceId}")
    public ResponseEntity<DeviceResource> decommission(
            @PathVariable @Positive Long deviceId
    ) {
        var updated = commands.handle(
                DeviceCommandFromResourceAssembler
                        .toDecommissionCommand(deviceId)
        );

        return ResponseEntity.ok(
                DeviceResourceFromEntityAssembler
                        .toResourceFromEntity(updated)
        );
    }

    private static List<Device> withHardwareId(List<Device> devices, String hardwareId) {
        String wanted = new HardwareIdentifier(hardwareId).value();

        return devices.stream()
                .filter(device -> device.getHardwareId().equals(wanted))
                .toList();
    }

    /** A platform administrator has no institution of its own: the parking lot gives it. */
    private Long institutionScope(Long parkingLotId) {
        var user = iam.getCurrentUser();

        return user.institutionId() == null
                ? queries.institutionOf(parkingLotId)
                : user.institutionId();
    }
}
