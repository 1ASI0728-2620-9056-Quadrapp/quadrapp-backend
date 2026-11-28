package com.upc.quadrapp.console.interfaces.rest;

import com.upc.quadrapp.console.application.ConsoleOverview;
import com.upc.quadrapp.console.application.ConsoleOverviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/console", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Console", description = "Composition for the operation console")
public class ConsoleController {

    private final ConsoleOverviewService console;

    @Operation(
            operationId = "getConsoleOverview",
            summary = "Get the state of a parking lot during the shift",
            description = "ADMIN and OPERATOR of the institution (403 for other roles). Capacity, free, occupied and "
                    + "unknown spaces, flow of the configured window, expected saturation and freshness (US29, TS17). "
                    + "A section that could not be read comes null and listed in unavailable (200); 404 when the "
                    + "parking lot does not exist or belongs to another institution."
    )
    @GetMapping("/overview")
    public ResponseEntity<ConsoleOverview> overview(@RequestParam Long lotId) {
        return ResponseEntity.ok(console.overview(lotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parking lot not found.")));
    }
}
