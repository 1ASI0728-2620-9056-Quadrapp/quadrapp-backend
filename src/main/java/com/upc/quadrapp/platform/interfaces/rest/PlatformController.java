package com.upc.quadrapp.platform.interfaces.rest;

import com.upc.quadrapp.platform.application.DevicePage;
import com.upc.quadrapp.platform.application.PlatformOverview;
import com.upc.quadrapp.platform.application.PlatformQueryService;
import com.upc.quadrapp.platform.application.PlatformQueryService.DeviceFilter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/platform", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Platform", description = "Views of every institution for the platform administrator")
public class PlatformController {

    private final PlatformQueryService platform;

    @Operation(
            operationId = "getPlatformOverview",
            summary = "Get the general dashboard of the platform",
            description = "Platform administrators only (403 for other roles). Institutions, global occupancy, device "
                    + "health, devices without communication and one row per institution with its parking lots (200)."
    )
    @GetMapping("/overview")
    public ResponseEntity<PlatformOverview> overview() {
        return ResponseEntity.ok(platform.overview());
    }

    @Operation(
            operationId = "getPlatformInstitution",
            summary = "Get the operation of one institution",
            description = "Platform administrators only (403 for other roles). Occupancy and device health of the "
                    + "institution and of each of its parking lots (200); 404 when it does not exist."
    )
    @GetMapping("/institutions/{institutionId}")
    public ResponseEntity<PlatformOverview.InstitutionRow> institution(@PathVariable Long institutionId) {
        return ResponseEntity.ok(platform.institution(institutionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Institution not found.")));
    }

    @Operation(
            operationId = "listPlatformDevices",
            summary = "List the devices of every institution",
            description = "Platform administrators only (403 for other roles). Devices in service, filtered by "
                    + "institution, parking lot, type (SPACE_SENSOR, PASS_SENSOR, GATEWAY), status (OPERATIONAL, "
                    + "LOW_BATTERY, UNREACHABLE) and part of the hardware id; page starts at 0 and size is at most "
                    + "100 (200). 400 for an invalid page."
    )
    @GetMapping("/devices")
    public ResponseEntity<DevicePage> devices(
            @RequestParam(required = false) Long institutionId,
            @RequestParam(required = false) Long parkingLotId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(platform.devices(
                new DeviceFilter(institutionId, parkingLotId, type, status, search), page, size));
    }

    public record ApiError(Instant timestamp, int status, String message) {}

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> invalidArgument(IllegalArgumentException error) {
        return ResponseEntity.badRequest()
                .body(new ApiError(Instant.now(), HttpStatus.BAD_REQUEST.value(), error.getMessage()));
    }
}
