package com.upc.quadrapp.parkingsensing.infrastructure.readings.http;

import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.persistence.DevicePersistencePort;
import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.readings.RejectedReadingStorePort;
import com.upc.quadrapp.parkingsensing.domain.model.aggregates.Device;
import com.upc.quadrapp.parkingsensing.domain.model.commands.ProcessSensorReadingCommand;
import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.DeviceStatus;
import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.DeviceType;
import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.GatewayKey;
import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.ReadingOutcome;
import com.upc.quadrapp.parkingsensing.domain.services.SensorReadingCommandService;
import com.upc.quadrapp.parkingsensing.infrastructure.mqtt.GatewayReading;
import com.upc.quadrapp.parkingsensing.infrastructure.mqtt.MalformedReadingException;
import com.upc.quadrapp.parkingsensing.infrastructure.mqtt.SensorReadingTranslator;
import com.upc.quadrapp.parkingsensing.infrastructure.readings.security.VerifiedGatewayPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;

/**
 * Receives the gateway readings sent over HTTP, the way in that needs no MQTT broker.
 * <p>
 * The gateway identifies itself with its hardware id and its key, and from there on a reading
 * follows the same path as one published over MQTT: the same payload, the same
 * {@link VerifiedGatewayPrincipal} and the same deduplication by {@code eventId}. A reading that
 * can never be processed is stored as rejected, like the MQTT ones. Any other failure reaches the
 * gateway as a server error, so it keeps the reading and sends it again.
 */
@Component
public class HttpReadingIngestion {

    private static final Logger LOGGER = LoggerFactory.getLogger(HttpReadingIngestion.class);

    private final DevicePersistencePort devices;
    private final SensorReadingTranslator translator;
    private final SensorReadingCommandService readings;
    private final RejectedReadingStorePort rejected;
    private final Clock clock;

    public HttpReadingIngestion(DevicePersistencePort devices, SensorReadingTranslator translator,
                                SensorReadingCommandService readings, RejectedReadingStorePort rejected,
                                @Qualifier("parkingSensingClock") Clock clock) {
        this.devices = devices;
        this.translator = translator;
        this.readings = readings;
        this.rejected = rejected;
        this.clock = clock;
    }

    public record Accepted(String eventId, ReadingOutcome outcome) {}

    public Accepted ingest(String gatewayHardwareId, String key, byte[] payload) {
        Device gateway = authenticate(gatewayHardwareId, key);
        String source = "http/" + gateway.getInstitutionId() + "/" + gateway.getHardwareId();

        GatewayReading reading;
        try {
            reading = translator.translate(gateway.getInstitutionId(), gateway.getHardwareId(), payload);
        } catch (MalformedReadingException malformed) {
            throw reject(source, payload, "Malformed message: " + malformed.getMessage());
        }

        try {
            return new Accepted(reading.reading().eventId(), process(reading));
        } catch (AccessDeniedException | SecurityException | IllegalArgumentException | IllegalStateException
                 | DataIntegrityViolationException permanent) {
            LOGGER.warn("Rejected reading {} from {}: {}", reading.reading().eventId(), source, permanent.toString());
            throw reject(source, payload, permanent.getMessage());
        }
    }

    private Device authenticate(String hardwareId, String key) {
        if (hardwareId == null || hardwareId.isBlank() || key == null || key.isBlank()) {
            throw new GatewayAuthenticationException();
        }
        return devices.findByHardwareId(hardwareId.trim())
                .filter(device -> device.getType() == DeviceType.GATEWAY)
                .filter(device -> device.getStatus() != DeviceStatus.DECOMMISSIONED)
                .filter(device -> new GatewayKey(key.trim()).matches(device.getApiKeyHash()))
                .orElseThrow(GatewayAuthenticationException::new);
    }

    private ReadingOutcome process(GatewayReading reading) {
        var principal = new VerifiedGatewayPrincipal(reading.institutionId(), reading.reading().gatewayHardwareId());
        SecurityContext previous = SecurityContextHolder.getContext();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of()));
        SecurityContextHolder.setContext(context);
        try {
            return readings.handle(new ProcessSensorReadingCommand(reading.institutionId(), reading.reading())).outcome();
        } finally {
            SecurityContextHolder.setContext(previous);
        }
    }

    private RejectedReadingException reject(String source, byte[] payload, String reason) {
        rejected.store(source, payload == null ? "" : new String(payload, StandardCharsets.UTF_8), reason, clock.instant());
        return new RejectedReadingException(reason);
    }
}
