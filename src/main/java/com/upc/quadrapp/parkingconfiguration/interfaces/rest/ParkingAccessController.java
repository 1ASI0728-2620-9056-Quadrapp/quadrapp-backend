package com.upc.quadrapp.parkingconfiguration.interfaces.rest;

import com.upc.quadrapp.parkingconfiguration.domain.model.queries.GetAccessesByParkingLotQuery;
import com.upc.quadrapp.parkingconfiguration.domain.services.ParkingConfigurationCommandService;
import com.upc.quadrapp.parkingconfiguration.domain.services.ParkingConfigurationQueryService;
import com.upc.quadrapp.parkingconfiguration.interfaces.rest.resources.AccessResource;
import com.upc.quadrapp.parkingconfiguration.interfaces.rest.resources.CreateAccessResource;
import com.upc.quadrapp.parkingconfiguration.interfaces.rest.resources.UpdateAccessResource;
import com.upc.quadrapp.parkingconfiguration.interfaces.rest.transform.ParkingConfigurationCommandFromResourceAssembler;
import com.upc.quadrapp.parkingconfiguration.interfaces.rest.transform.ParkingConfigurationResourceFromEntityAssembler;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping(produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Parking Accesses", description = "Create, update and query the accesses of a parking lot.")
public class ParkingAccessController {

    private final ParkingConfigurationCommandService commands;
    private final ParkingConfigurationQueryService queries;

    @Operation(
            operationId = "createParkingAccess",
            summary = "Create an access of a parking lot",
            description = "Institution administrators. Adds an ENTRY, EXIT or BIDIRECTIONAL access to the "
                    + "parking lot (201, with the access's Location); 400 for invalid data, 403 for other "
                    + "roles, 404 when the parking lot does not exist or belongs to another institution and "
                    + "409 when the name already exists in the parking lot."
    )
    @PostMapping(
            value = "/api/v1/parking-lots/{parkingLotId}/accesses",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<AccessResource> create(
            @PathVariable Long parkingLotId,
            @Valid @RequestBody CreateAccessResource resource
    ) {
        var created = commands.handle(
                ParkingConfigurationCommandFromResourceAssembler
                        .toCommand(parkingLotId, resource)
        );

        return ResponseEntity
                .created(Locations.of("/api/v1/accesses/{id}", created.getId()))
                .body(
                        ParkingConfigurationResourceFromEntityAssembler
                                .toResourceFromEntity(created)
                );
    }

    @Operation(
            operationId = "listParkingAccesses",
            summary = "List the accesses of a parking lot",
            description = "Any user of the institution that owns the parking lot. Returns its accesses (200); "
                    + "404 when the parking lot does not exist or belongs to another institution."
    )
    @GetMapping("/api/v1/parking-lots/{parkingLotId}/accesses")
    public ResponseEntity<List<AccessResource>> list(
            @PathVariable Long parkingLotId
    ) {
        var result = queries.handle(
                new GetAccessesByParkingLotQuery(parkingLotId)
        );

        return ResponseEntity.ok(
                result.stream()
                        .map(
                                ParkingConfigurationResourceFromEntityAssembler
                                        ::toResourceFromEntity
                        )
                        .toList()
        );
    }

    @Operation(
            operationId = "updateParkingAccess",
            summary = "Update part of an access",
            description = "Institution administrators. Changes only the fields sent: name, type and "
                    + "flowCountingEnabled, which turns the flow counting of the access on or off. Returns the "
                    + "access (200); 400 for invalid data, 403 for other roles, 404 when the access does not "
                    + "exist or belongs to another institution and 409 when the name already exists in the "
                    + "parking lot."
    )
    @PatchMapping(
            value = "/api/v1/accesses/{accessId}",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<AccessResource> update(
            @PathVariable Long accessId,
            @Valid @RequestBody UpdateAccessResource resource
    ) {
        var updated = commands.handle(
                ParkingConfigurationCommandFromResourceAssembler
                        .toCommand(accessId, resource)
        );

        return ResponseEntity.ok(
                ParkingConfigurationResourceFromEntityAssembler
                        .toResourceFromEntity(updated)
        );
    }
}
