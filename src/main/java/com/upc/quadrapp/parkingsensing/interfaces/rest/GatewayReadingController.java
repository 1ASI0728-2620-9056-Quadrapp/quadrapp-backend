package com.upc.quadrapp.parkingsensing.interfaces.rest;

import com.upc.quadrapp.parkingsensing.infrastructure.readings.http.GatewayAuthenticationException;
import com.upc.quadrapp.parkingsensing.infrastructure.readings.http.HttpReadingIngestion;
import com.upc.quadrapp.parkingsensing.infrastructure.readings.http.RejectedReadingException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/** Way in for the edge gateways; they have no user session, so their own key authenticates them. */
@RestController
@RequiredArgsConstructor
@Tag(name = "Gateway Readings", description = "Sensor readings sent by the edge gateways over HTTP")
public class GatewayReadingController {

    private final HttpReadingIngestion ingestion;

    @Operation(
            operationId = "ingestGatewayReading",
            summary = "Send one sensor reading from a gateway",
            description = "Edge gateways, with the headers X-Gateway-Id (hardware id) and X-Gateway-Key. The body "
                    + "is the MQTT reading payload. 200 with the outcome (a repeated eventId answers the same); "
                    + "401 for an unknown gateway or a wrong key, 422 for a reading that can never be processed, "
                    + "which the gateway must not send again. On any 5xx the gateway keeps the reading and retries."
    )
    @PostMapping(
            value = "/api/v1/gateway-readings",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<HttpReadingIngestion.Accepted> ingest(
            @RequestHeader(value = "X-Gateway-Id", required = false) String gatewayId,
            @RequestHeader(value = "X-Gateway-Key", required = false) String gatewayKey,
            @RequestBody byte[] payload
    ) {
        return ResponseEntity.ok(ingestion.ingest(gatewayId, gatewayKey, payload));
    }

    @ExceptionHandler(GatewayAuthenticationException.class)
    public ResponseEntity<ParkingSensingExceptionHandler.ApiError> unauthenticated(GatewayAuthenticationException error) {
        return error(HttpStatus.UNAUTHORIZED, error.getMessage());
    }

    @ExceptionHandler(RejectedReadingException.class)
    public ResponseEntity<ParkingSensingExceptionHandler.ApiError> rejected(RejectedReadingException error) {
        return error(HttpStatus.UNPROCESSABLE_CONTENT, error.getMessage());
    }

    private static ResponseEntity<ParkingSensingExceptionHandler.ApiError> error(HttpStatus status, String message) {
        return ResponseEntity.status(status)
                .body(new ParkingSensingExceptionHandler.ApiError(Instant.now(), status.value(), message));
    }
}
