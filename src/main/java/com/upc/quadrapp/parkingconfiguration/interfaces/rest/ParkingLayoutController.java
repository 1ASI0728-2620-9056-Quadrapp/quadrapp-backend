
package com.upc.quadrapp.parkingconfiguration.interfaces.rest;

import com.upc.quadrapp.parkingconfiguration.domain.model.queries.*;
import com.upc.quadrapp.parkingconfiguration.domain.services.ParkingConfigurationCommandService;
import com.upc.quadrapp.parkingconfiguration.domain.services.ParkingConfigurationQueryService;
import com.upc.quadrapp.parkingconfiguration.interfaces.rest.resources.*;
import com.upc.quadrapp.parkingconfiguration.interfaces.rest.transform.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping(produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Parking Layout", description = "Create and query zones, levels and parking spaces, and read and publish the layout.")
public class ParkingLayoutController {

    private final ParkingConfigurationCommandService commands;
    private final ParkingConfigurationQueryService queries;

    @Operation(
            operationId = "createZone",
            summary = "Create a zone in a parking lot",
            description = "Institution administrators. Adds a zone to the parking lot (201); 400 for invalid "
                    + "data, 403 for other roles, 404 when the parking lot does not exist or belongs to "
                    + "another institution and 409 when the name already exists in the parking lot."
    )
    @PostMapping(
            value = "/api/v1/parking-lots/{parkingLotId}/zones",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<ZoneResource> createZone(
            @PathVariable Long parkingLotId,
            @Valid @RequestBody CreateZoneResource resource
    ) {
        var created = commands.handle(
                ParkingConfigurationCommandFromResourceAssembler
                        .toCommand(parkingLotId, resource)
        );

        return ResponseEntity
                .created(Locations.of("/api/v1/zones/{id}", created.getId()))
                .body(
                        ParkingConfigurationResourceFromEntityAssembler
                                .toResourceFromEntity(created)
                );
    }

    @Operation(
            operationId = "listZones",
            summary = "List the zones of a parking lot",
            description = "Any user of the institution that owns the parking lot. Returns its zones (200); 404 "
                    + "when the parking lot does not exist or belongs to another institution."
    )
    @GetMapping("/api/v1/parking-lots/{parkingLotId}/zones")
    public ResponseEntity<List<ZoneResource>> listZones(
            @PathVariable Long parkingLotId
    ) {
        var result = queries.handle(
                new GetZonesByParkingLotQuery(parkingLotId)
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
            operationId = "createLevel",
            summary = "Create a level in a zone",
            description = "Institution administrators. Adds a level to the zone (201); 400 for invalid data, "
                    + "403 for other roles, 404 when the zone does not exist or belongs to another "
                    + "institution and 409 when the name already exists in the zone."
    )
    @PostMapping(
            value = "/api/v1/zones/{zoneId}/levels",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<LevelResource> createLevel(
            @PathVariable Long zoneId,
            @Valid @RequestBody CreateLevelResource resource
    ) {
        var created = commands.handle(
                ParkingConfigurationCommandFromResourceAssembler
                        .toCommand(zoneId, resource)
        );

        return ResponseEntity
                .created(Locations.of("/api/v1/levels/{id}", created.getId()))
                .body(
                        ParkingConfigurationResourceFromEntityAssembler
                                .toResourceFromEntity(created)
                );
    }

    @Operation(
            operationId = "listLevels",
            summary = "List the levels of a zone",
            description = "Any user of the institution that owns the zone. Returns its levels (200); 404 when "
                    + "the zone does not exist or belongs to another institution."
    )
    @GetMapping("/api/v1/zones/{zoneId}/levels")
    public ResponseEntity<List<LevelResource>> listLevels(
            @PathVariable Long zoneId
    ) {
        var result = queries.handle(
                new GetLevelsByZoneQuery(zoneId)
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
            operationId = "createSpace",
            summary = "Create a parking space in a level",
            description = "Institution administrators. Adds a parking space to the level (201); 400 for invalid "
                    + "data, 403 for other roles, 404 when the level does not exist or belongs to another "
                    + "institution and 409 when the label already exists in the level."
    )
    @PostMapping(
            value = "/api/v1/levels/{levelId}/spaces",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<SpaceResource> createSpace(
            @PathVariable Long levelId,
            @Valid @RequestBody CreateSpaceResource resource
    ) {
        var created = commands.handle(
                ParkingConfigurationCommandFromResourceAssembler
                        .toCommand(levelId, resource)
        );

        return ResponseEntity
                .created(Locations.of("/api/v1/spaces/{id}", created.getId()))
                .body(
                        ParkingConfigurationResourceFromEntityAssembler
                                .toResourceFromEntity(created)
                );
    }

    @Operation(
            operationId = "listSpaces",
            summary = "List the parking spaces of a level",
            description = "Any user of the institution that owns the level. Returns its spaces (200); 404 when "
                    + "the level does not exist or belongs to another institution."
    )
    @GetMapping("/api/v1/levels/{levelId}/spaces")
    public ResponseEntity<List<SpaceResource>> listSpaces(
            @PathVariable Long levelId
    ) {
        var result = queries.handle(
                new GetSpacesByLevelQuery(levelId)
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
            operationId = "updateSpace",
            summary = "Update part of a parking space",
            description = "Institution administrators. Changes only the fields sent: label, type and active, "
                    + "which disables (false) or enables (true) the space; at least one field is required. "
                    + "Returns the space (200); 400 for invalid data or an empty body, 403 for other roles, "
                    + "404 when the space does not exist or belongs to another institution and 409 when the "
                    + "label already exists in the level. The change reaches the apps when the layout is "
                    + "published again."
    )
    @PatchMapping(
            value = "/api/v1/spaces/{spaceId}",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<SpaceResource> updateSpace(
            @PathVariable Long spaceId,
            @Valid @RequestBody UpdateSpaceResource resource
    ) {
        var updated = commands.handle(
                ParkingConfigurationCommandFromResourceAssembler
                        .toCommand(spaceId, resource)
        );

        return ResponseEntity.ok(
                ParkingConfigurationResourceFromEntityAssembler
                        .toResourceFromEntity(updated)
        );
    }

    @Operation(
            operationId = "getParkingLayout",
            summary = "Get the layout of a parking lot",
            description = "Any user of the institution that owns the parking lot, drivers included. Returns its "
                    + "zones, levels, active spaces and accesses with the layout version, which is also the "
                    + "ETag (200); 304 without a body when If-None-Match holds the current ETag and 404 when "
                    + "the parking lot does not exist or belongs to another institution. Space status is not "
                    + "included; Occupancy delivers it."
    )
    @GetMapping("/api/v1/parking-lots/{parkingLotId}/layout")
    public ResponseEntity<ParkingLayoutResource> getLayout(
            @PathVariable Long parkingLotId,
            @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch
    ) {
        var layout = queries.handle(
                new GetParkingLayoutQuery(parkingLotId)
        );

        String etag = etagOf(layout.parkingLot().getLayoutVersion());

        if (matches(ifNoneMatch, etag)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED)
                    .eTag(etag)
                    .build();
        }

        return ResponseEntity.ok()
                .eTag(etag)
                .body(
                        ParkingConfigurationResourceFromEntityAssembler
                                .toResourceFromLayout(layout)
                );
    }

    @Operation(
            operationId = "publishParkingLayout",
            summary = "Publish the layout of a parking lot",
            description = "Institution administrators. Publishes the current zones, levels, spaces and accesses "
                    + "as the next layout version, so the apps download it again (201, with the layout's "
                    + "Location and the new ETag). The body is optional: with {\"baseVersion\": n} it "
                    + "publishes only while n is still the current layout version and answers 409, changing "
                    + "nothing, when another publication came first; without a body it publishes over the "
                    + "current version. 400 for invalid data, 403 for other roles, 404 when the parking lot "
                    + "does not exist or belongs to another institution and 422 when the layout has no spaces."
    )
    @PostMapping("/api/v1/parking-lots/{parkingLotId}/layout/publications")
    public ResponseEntity<ParkingLayoutResource> publishLayout(
            @PathVariable Long parkingLotId,
            @Valid @RequestBody(required = false) PublishLayoutResource resource
    ) {
        var published = commands.handle(
                ParkingConfigurationCommandFromResourceAssembler
                        .toCommand(parkingLotId, resource)
        );

        var layout = queries.handle(
                new GetParkingLayoutQuery(published.getId())
        );

        return ResponseEntity
                .created(Locations.of("/api/v1/parking-lots/{id}/layout", published.getId()))
                .eTag(etagOf(published.getLayoutVersion()))
                .body(
                        ParkingConfigurationResourceFromEntityAssembler
                                .toResourceFromLayout(layout)
                );
    }

    private static String etagOf(int layoutVersion) {
        return "\"" + layoutVersion + "\"";
    }

    /** If-None-Match holds the ETag, alone, in a list, weak or as {@code *}. */
    private static boolean matches(String ifNoneMatch, String etag) {
        if (ifNoneMatch == null || ifNoneMatch.isBlank()) {
            return false;
        }

        for (String candidate : ifNoneMatch.split(",")) {
            String value = candidate.trim();
            if (value.startsWith("W/")) {
                value = value.substring(2);
            }
            if (value.equals("*") || value.equals(etag)) {
                return true;
            }
        }

        return false;
    }
}
