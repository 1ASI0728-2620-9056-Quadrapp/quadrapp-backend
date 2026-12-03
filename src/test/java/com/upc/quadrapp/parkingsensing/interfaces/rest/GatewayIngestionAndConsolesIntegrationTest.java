package com.upc.quadrapp.parkingsensing.interfaces.rest;

import com.jayway.jsonpath.JsonPath;
import com.upc.quadrapp.iam.application.internal.outboundservices.mail.InvitationDeliveryService;
import com.upc.quadrapp.iam.application.internal.outboundservices.security.CurrentUserService;
import com.upc.quadrapp.occupancy.OccupancyTestLayout;
import com.upc.quadrapp.parkingsensing.domain.services.DeviceHealthService;
import com.upc.quadrapp.support.QuadrappIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The path of a reading without an MQTT broker (edge over HTTP, sensing, occupancy), the health of
 * the devices, and the views the operation console and the platform administrator read.
 */
@QuadrappIntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "quadrapp.scheduling.enabled=false")
class GatewayIngestionAndConsolesIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DeviceHealthService health;
    @MockitoBean
    private CurrentUserService currentUser;
    @MockitoBean
    private InvitationDeliveryService invitations;

    private OccupancyTestLayout layout;
    private String suffix;
    private long admin;
    private long driver;
    private long platformAdmin;
    private long gateway;
    private long sensor;

    @BeforeEach
    void lotWithAGatewayAndASensor() throws Exception {
        layout = OccupancyTestLayout.create(jdbc, 2, 10);
        suffix = UUID.randomUUID().toString().substring(0, 8);
        admin = user("ADMIN", layout.institutionId);
        driver = user("DRIVER", layout.institutionId);
        platformAdmin = user("PLATFORM_ADMIN", null);
        as(admin);
        gateway = id(send(post("/api/v1/devices"), "{\"parkingLotId\": %d, \"hardwareId\": \"gw-%s\", \"type\": \"GATEWAY\", "
                + "\"reportIntervalSeconds\": 60}", layout.parkingLotId, suffix).andExpect(status().isCreated()));
        sensor = id(send(post("/api/v1/devices"), "{\"parkingLotId\": %d, \"hardwareId\": \"ss-%s\", "
                + "\"type\": \"SPACE_SENSOR\", \"reportIntervalSeconds\": 60, \"gatewayId\": %d}",
                layout.parkingLotId, suffix, gateway).andExpect(status().isCreated()));
        send(put("/api/v1/devices/" + sensor + "/assignment"), "{\"spaceId\": %d}", layout.space(0))
                .andExpect(status().isOk());
    }

    @Test
    void aReadingSentOverHttpChangesTheOccupancyOfTheSpace() throws Exception {
        String key = issueKey();
        Instant start = Instant.now().minusSeconds(60).truncatedTo(ChronoUnit.MILLIS);

        reading(key, "SPACE", "\"state\": \"OCCUPIED\", \"battery\": 90,", start)
                .andExpect(status().isOk()).andExpect(jsonPath("$.outcome").value("PENDING"));
        reading(key, "SPACE", "\"state\": \"OCCUPIED\",", start.plusSeconds(15))
                .andExpect(status().isOk()).andExpect(jsonPath("$.outcome").value("CONFIRMED"));
        eventually("OCCUPIED");

        as(layout.userId);
        getAs("/api/v1/devices/health?parkingLotId=" + layout.parkingLotId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serverTime").exists())
                .andExpect(jsonPath("$.devices[1].batteryPct").value(90))
                .andExpect(jsonPath("$.devices[1].status").value("OPERATIONAL"))
                .andExpect(jsonPath("$.devices[1].spaceLabel").value("S-1"))
                .andExpect(jsonPath("$.devices[1].expectedReportIntervalSec").value(60));
        getAs("/api/v1/parking-lots/" + layout.parkingLotId + "/overview")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lotId").value(layout.parkingLotId))
                .andExpect(jsonPath("$.capacity").value(2))
                .andExpect(jsonPath("$.occupied").value(1))
                .andExpect(jsonPath("$.unknown").value(1))
                .andExpect(jsonPath("$.stale").value(false))
                .andExpect(jsonPath("$.flow.entries").value(0))
                .andExpect(jsonPath("$.flow.windowMin").value(15))
                .andExpect(jsonPath("$.saturation").doesNotExist())
                .andExpect(jsonPath("$.unavailable[0]").value("saturation"));

        as(driver);
        getAs("/api/v1/devices/health?parkingLotId=" + layout.parkingLotId).andExpect(status().isForbidden());
        getAs("/api/v1/parking-lots/" + layout.parkingLotId + "/overview").andExpect(status().isForbidden());
    }

    @Test
    void theOverviewSplitsTheFlowOfTheWindowByAccess() throws Exception {
        long sideGate = access("Side gate", true);
        Instant now = Instant.now();
        passage(layout.accessId, "IN", now.minus(Duration.ofMinutes(2)));
        passage(layout.accessId, "IN", now.minus(Duration.ofMinutes(5)));
        passage(layout.accessId, "OUT", now.minus(Duration.ofMinutes(7)));
        passage(sideGate, "IN", now.minus(Duration.ofMinutes(1)));
        passage(sideGate, "OUT", now.minus(Duration.ofMinutes(3)));
        passage(sideGate, "OUT", now.minus(Duration.ofMinutes(4)));
        passage(sideGate, "OUT", now.minus(Duration.ofMinutes(10)));
        passage(sideGate, "IN", now.minus(Duration.ofMinutes(20)));
        as(admin);

        getAs("/api/v1/parking-lots/" + layout.parkingLotId + "/overview")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.flow.entries").value(3))
                .andExpect(jsonPath("$.flow.exits").value(4))
                .andExpect(jsonPath("$.flow.windowMin").value(15))
                .andExpect(jsonPath("$.flow.accesses.length()").value(2))
                .andExpect(jsonPath("$.flow.accesses[0].accessId").value(layout.accessId))
                .andExpect(jsonPath("$.flow.accesses[0].entries").value(2))
                .andExpect(jsonPath("$.flow.accesses[0].exits").value(1))
                .andExpect(jsonPath("$.flow.accesses[1].accessId").value(sideGate))
                .andExpect(jsonPath("$.flow.accesses[1].entries").value(1))
                .andExpect(jsonPath("$.flow.accesses[1].exits").value(3));
    }

    @Test
    void theLotTotalsOfTheFlowStillCountOnlyTheWindowAndTheAccessesThatCountFlow() throws Exception {
        long exitOnly = access("Exit lane", false);
        Instant now = Instant.now();
        passage(layout.accessId, "IN", now.minus(Duration.ofMinutes(2)));
        passage(layout.accessId, "OUT", now.minus(Duration.ofMinutes(6)));
        passage(layout.accessId, "IN", now.minus(Duration.ofMinutes(30)));
        passage(exitOnly, "OUT", now.minus(Duration.ofMinutes(1)));
        as(admin);

        getAs("/api/v1/parking-lots/" + layout.parkingLotId + "/overview")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.flow.entries").value(1))
                .andExpect(jsonPath("$.flow.exits").value(1))
                .andExpect(jsonPath("$.flow.windowMin").value(15));
    }

    @Test
    void theOverviewIsAReadModelOfTheParkingLotAndNoOtherCompositeRouteExists() throws Exception {
        long otherInstitutionLot = OccupancyTestLayout.create(jdbc, 1, 10).parkingLotId;
        as(admin);

        getAs("/api/v1/parking-lots/" + otherInstitutionLot + "/overview").andExpect(status().isNotFound());
        getAs("/api/v1/console/overview?lotId=" + layout.parkingLotId).andExpect(status().isNotFound());
        getAs("/api/v1/mobile/home?lotId=" + layout.parkingLotId).andExpect(status().isNotFound());
    }

    @Test
    void aWrongKeyIs401AndAReadingThatCanNeverBeProcessedIs422AndStored() throws Exception {
        reading("no-key-was-issued", "HEARTBEAT", "", Instant.now()).andExpect(status().isUnauthorized());
        String key = issueKey();
        reading(key + "x", "HEARTBEAT", "", Instant.now()).andExpect(status().isUnauthorized());
        reading(key, "PASS", "\"direction\": \"IN\",", Instant.now()).andExpect(status().isUnprocessableContent());
        mvc.perform(post("/api/v1/gateway-readings").contentType(MediaType.APPLICATION_JSON)
                        .header("X-Gateway-Id", "gw-" + suffix).header("X-Gateway-Key", key).content("{\"eventId\": 1}"))
                .andExpect(status().isUnprocessableContent());
        assertThat(jdbc.queryForObject("select count(*) from sensing.rejected_readings where topic = ?", Integer.class,
                "http/" + layout.institutionId + "/gw-" + suffix)).isEqualTo(2);

        String renewed = issueKey();
        reading(key, "HEARTBEAT", "", Instant.now()).andExpect(status().isUnauthorized());
        reading(renewed, "HEARTBEAT", "", Instant.now()).andExpect(status().isOk());

        as(driver);
        send(post("/api/v1/devices/" + gateway + "/gateway-keys"), "").andExpect(status().isForbidden());
    }

    @Test
    void aSilentSensorIsUnreachableAndItsSpaceUnknownUntilItReportsAgain() throws Exception {
        String key = issueKey();
        Instant start = Instant.now().minus(Duration.ofMinutes(10)).truncatedTo(ChronoUnit.MILLIS);
        reading(key, "SPACE", "\"state\": \"FREE\",", start).andExpect(status().isOk());
        reading(key, "SPACE", "\"state\": \"FREE\",", start.plusSeconds(15)).andExpect(status().isOk());
        eventually("FREE");

        assertThat(health.detectSilentDevices()).isPositive();
        eventually("UNKNOWN");
        assertThat(jdbc.queryForObject("select count(*) from sensing.device_incidents where device_id = ? "
                + "and type = 'NO_HEARTBEAT' and resolved_at is null", Integer.class, sensor)).isEqualTo(1);

        Instant back = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        reading(key, "SPACE", "\"state\": \"FREE\", \"battery\": 5,", back).andExpect(status().isOk());
        reading(key, "SPACE", "\"state\": \"FREE\",", back.plusSeconds(15))
                .andExpect(jsonPath("$.outcome").value("CONFIRMED"));
        eventually("FREE");
        assertThat(jdbc.queryForObject("select status from sensing.devices where id = ?", String.class, sensor))
                .isEqualTo("LOW_BATTERY");
    }

    @Test
    void aReplacedDeviceHandsOverItsSpaceAndAReplacedGatewayItsSensors() throws Exception {
        long newSensor = id(send(post("/api/v1/devices/" + sensor + "/replacements"),
                "{\"hardwareId\": \"ss2-%s\"}", suffix)
                .andExpect(status().isCreated()).andExpect(jsonPath("$.spaceId").value(layout.space(0))));
        assertThat(jdbc.queryForObject("select replaced_by from sensing.devices where id = ?", Long.class, sensor))
                .isEqualTo(newSensor);
        long newGateway = id(send(post("/api/v1/devices/" + gateway + "/replacements"),
                "{\"hardwareId\": \"gw2-%s\"}", suffix).andExpect(status().isCreated()));
        assertThat(jdbc.queryForObject("select gateway_id from sensing.devices where id = ?", Long.class, newSensor))
                .isEqualTo(newGateway);
        send(post("/api/v1/devices/" + sensor + "/replacements"), "{\"hardwareId\": \"ss3-%s\"}", suffix)
                .andExpect(status().isConflict());
    }

    @Test
    void thePlatformAdministratorSeesEveryInstitutionAndNobodyElseDoes() throws Exception {
        as(platformAdmin);
        getAs("/api/v1/platform/overview").andExpect(status().isOk())
                .andExpect(jsonPath("$.institutionRows[?(@.id == %d)].devices.total", layout.institutionId).value(2));
        getAs("/api/v1/platform/institutions/" + layout.institutionId).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.parkingLots[0].occupancy.capacity").value(2));
        getAs("/api/v1/platform/devices?search=ss-" + suffix).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].spaceLabel").value("S-1"));
        getAs("/api/v1/platform/devices?size=1000").andExpect(status().isBadRequest());
        send(post("/api/v1/devices"), "{\"parkingLotId\": %d, \"hardwareId\": \"pl-%s\", \"type\": \"GATEWAY\", "
                + "\"reportIntervalSeconds\": 60}", layout.parkingLotId, suffix)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.institutionId").value(layout.institutionId));
        for (long user : new long[]{admin, driver}) {
            as(user);
            getAs("/api/v1/platform/overview").andExpect(status().isForbidden());
            getAs("/api/v1/platform/devices").andExpect(status().isForbidden());
            getAs("/api/v1/iam/institutions").andExpect(status().isForbidden());
        }
    }

    @Test
    void onboardingIsAllOrNothing() throws Exception {
        as(platformAdmin);
        String onboarding = "{\"name\": \"%s\", \"domains\": [\"%s\", \"%s\"], \"adminEmail\": \"%s\"}";
        String taken = "taken" + suffix + ".edu";
        send(post("/api/v1/iam/institutions/onboardings"), onboarding, "First " + suffix, taken,
                "b" + suffix + ".edu", "boss@" + taken).andExpect(status().isCreated());
        verify(invitations).send(eq("boss@" + taken), any());
        getAs("/api/v1/iam/institutions?search=" + taken).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("ONBOARDING"))
                .andExpect(jsonPath("$[0].domains.length()").value(2))
                .andExpect(jsonPath("$[0].firstAdministrator.status").value("INVITED"));

        String fresh = "fresh" + suffix + ".edu";
        send(post("/api/v1/iam/institutions/onboardings"), onboarding, "Second " + suffix, fresh, taken,
                "boss@" + fresh).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select count(*) from iam.institutions where name = ?", Integer.class,
                "Second " + suffix)).isZero();
        verify(invitations, never()).send(eq("boss@" + fresh), any());

        as(admin);
        send(post("/api/v1/iam/institutions/onboardings"), onboarding, "Third " + suffix, "c" + suffix + ".edu",
                "d" + suffix + ".edu", "boss@c" + suffix + ".edu").andExpect(status().isForbidden());
    }

    private String issueKey() throws Exception {
        as(admin);
        return JsonPath.read(send(post("/api/v1/devices/" + gateway + "/gateway-keys"), "")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.gatewayKey");
    }

    /** Sent by the edge: no user session, only the gateway headers. */
    private ResultActions reading(String key, String kind, String fields, Instant at) throws Exception {
        return mvc.perform(post("/api/v1/gateway-readings").contentType(MediaType.APPLICATION_JSON)
                .header("X-Gateway-Id", "gw-" + suffix).header("X-Gateway-Key", key)
                .content("{\"eventId\": \"%s\", \"sensorId\": \"ss-%s\", \"kind\": \"%s\", %s \"ts\": \"%s\"}"
                        .formatted(UUID.randomUUID(), suffix, kind, fields, at)));
    }

    /** Occupancy applies the sensing events after the commit, on another thread. */
    private void eventually(String expected) throws InterruptedException {
        String current = null;
        for (int i = 0; i < 100; i++) {
            var found = jdbc.queryForList("select status from occupancy.space_occupancy where space_id = ?",
                    String.class, layout.space(0));
            current = found.isEmpty() ? null : found.getFirst();
            if (expected.equals(current)) {
                return;
            }
            Thread.sleep(50);
        }
        assertThat(current).isEqualTo(expected);
    }

    private long access(String name, boolean flowCounting) {
        return jdbc.queryForObject("insert into configuration.accesses (lot_id, name, type, flow_counting_enabled, "
                + "created_at, updated_at) values (?, ?, 'ENTRY', ?, now(), now()) returning id", Long.class,
                layout.parkingLotId, name, flowCounting);
    }

    /** A passage as Occupancy records it from a Parking Sensing event. */
    private void passage(long accessId, String direction, Instant passedAt) {
        jdbc.update("insert into occupancy.vehicle_passages (event_id, tenant_id, parking_lot_id, access_point_id, "
                + "direction, passed_at, recorded_at) values (?, ?, ?, ?, ?, ?, now())", UUID.randomUUID().toString(),
                layout.institutionId, layout.parkingLotId, accessId, direction, Timestamp.from(passedAt));
    }

    private long user(String role, Long institutionId) {
        return jdbc.queryForObject("insert into iam.users (institution_id, role, email, status) "
                        + "values (?, ?, ?, 'ACTIVE') returning id", Long.class, institutionId, role,
                role.toLowerCase() + "-" + UUID.randomUUID() + "@gateway.test");
    }

    private void as(long userId) {
        when(currentUser.requireAuthenticatedUserId()).thenReturn(userId);
    }

    private ResultActions getAs(String path) throws Exception {
        return mvc.perform(get(path).with(jwt()));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body, Object... args) throws Exception {
        return mvc.perform(request.with(jwt()).contentType(MediaType.APPLICATION_JSON).content(body.formatted(args)));
    }

    private static MockHttpServletRequestBuilder put(String path) {
        return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(path);
    }

    private static long id(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }
}
