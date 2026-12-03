package com.upc.quadrapp.parkingconfiguration.interfaces.rest;

import com.jayway.jsonpath.JsonPath;
import com.upc.quadrapp.parkingconfiguration.application.internal.outboundservices.persistence.ParkingLotPersistencePort;
import com.upc.quadrapp.parkingconfiguration.domain.model.exceptions.LayoutVersionConflictException;
import com.upc.quadrapp.support.QuadrappIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The Parking Configuration REST contract of the report (5.2): parking lots and accesses change
 * with partial updates, the layout of a lot is one resource revalidated with its version as
 * {@code ETag}, publishing it creates a publication, and every creation answers 201 with the
 * {@code Location} of the created resource.
 */
@QuadrappIntegrationTest
@AutoConfigureMockMvc
class ParkingConfigurationRestContractIntegrationTest {

    private static final String BASE = "http://localhost/api/v1";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ParkingLotPersistencePort lots;

    private String suffix;
    private long adminId;
    private long operatorId;
    private long driverId;
    private long otherAdminId;
    private long lotId;

    @BeforeEach
    void anInstitutionWithAParkingLot() throws Exception {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        long institutionId = institution("Own " + suffix);
        long otherInstitutionId = institution("Other " + suffix);
        adminId = user(institutionId, "ADMIN", "admin@own-" + suffix + ".test");
        operatorId = user(institutionId, "OPERATOR", "ops@own-" + suffix + ".test");
        driverId = user(institutionId, "DRIVER", "driver@own-" + suffix + ".test");
        otherAdminId = user(otherInstitutionId, "ADMIN", "admin@other-" + suffix + ".test");

        ResultActions lot = send(adminId, post("/api/v1/parking-lots"), """
                {"name": "Lot %s", "address": "Av. Universitaria 1801", "saturationThresholdPct": 90}
                """.formatted(suffix))
                .andExpect(status().isCreated());
        lotId = idOf(lot);
        lot.andExpect(header().string(HttpHeaders.LOCATION, BASE + "/parking-lots/" + lotId));
    }

    @Test
    void anAdministratorUpdatesPartOfAParkingLotIncludingItsOperatingSettings() throws Exception {
        send(adminId, patch("/api/v1/parking-lots/{id}", lotId), """
                {"name": "Renamed %s", "saturationThresholdPct": 80, "lowAvailabilityPct": 20}
                """.formatted(suffix))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(lotId))
                .andExpect(jsonPath("$.name").value("Renamed " + suffix))
                .andExpect(jsonPath("$.address").value("Av. Universitaria 1801"))
                .andExpect(jsonPath("$.saturationThresholdPct").value(80))
                .andExpect(jsonPath("$.lowAvailabilityPct").value(20))
                .andExpect(jsonPath("$.flowWindowMinutes").value(15));

        Map<String, Object> row = lotRow();
        assertThat(row.get("name")).isEqualTo("Renamed " + suffix);
        assertThat(row.get("address")).isEqualTo("Av. Universitaria 1801");
        assertThat(((Number) row.get("saturation_threshold_pct")).intValue()).isEqualTo(80);
        assertThat(((Number) row.get("low_availability_pct")).intValue()).isEqualTo(20);
    }

    @Test
    void aParkingLotUpdateIsRejectedWithoutChangingIt() throws Exception {
        send(adminId, post("/api/v1/parking-lots"), "{\"name\": \"Taken " + suffix + "\"}")
                .andExpect(status().isCreated());

        send(adminId, patch("/api/v1/parking-lots/{id}", lotId), "{\"saturationThresholdPct\": 40}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("saturationThresholdPct: must be greater than or equal to 50"));
        send(adminId, patch("/api/v1/parking-lots/{id}", lotId), "{\"name\": \"Taken " + suffix + "\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Parking lot name already exists in this institution."));
        send(operatorId, patch("/api/v1/parking-lots/{id}", lotId), "{\"saturationThresholdPct\": 70}")
                .andExpect(status().isForbidden());
        send(otherAdminId, patch("/api/v1/parking-lots/{id}", lotId), "{\"saturationThresholdPct\": 70}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Parking lot not found."));

        Map<String, Object> row = lotRow();
        assertThat(row.get("name")).isEqualTo("Lot " + suffix);
        assertThat(((Number) row.get("saturation_threshold_pct")).intValue()).isEqualTo(90);
    }

    @Test
    void aParkingLotIsStillReadAsBefore() throws Exception {
        mvc.perform(get("/api/v1/parking-lots/{id}", lotId).with(as(operatorId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(lotId))
                .andExpect(jsonPath("$.name").value("Lot " + suffix))
                .andExpect(jsonPath("$.layoutVersion").value(0));
        mvc.perform(get("/api/v1/parking-lots/{id}", lotId).with(as(otherAdminId)))
                .andExpect(status().isNotFound());
        send(adminId, put("/api/v1/parking-lots/{id}/settings", lotId), "{\"saturationThresholdPct\": 70}")
                .andExpect(status().isNotFound());
    }

    @Test
    void anAdministratorTurnsFlowCountingOnWithAPartialUpdateOfTheAccess() throws Exception {
        ResultActions created = send(adminId, post("/api/v1/parking-lots/{id}/accesses", lotId), """
                {"name": "North gate", "type": "ENTRY"}
                """).andExpect(status().isCreated());
        long accessId = idOf(created);
        created.andExpect(header().string(HttpHeaders.LOCATION, BASE + "/accesses/" + accessId));
        send(adminId, post("/api/v1/parking-lots/{id}/accesses", lotId), "{\"name\": \"South gate\", \"type\": \"EXIT\"}")
                .andExpect(status().isCreated());

        send(adminId, patch("/api/v1/accesses/{id}", accessId), "{\"flowCountingEnabled\": true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(accessId))
                .andExpect(jsonPath("$.parkingLotId").value(lotId))
                .andExpect(jsonPath("$.name").value("North gate"))
                .andExpect(jsonPath("$.type").value("ENTRY"))
                .andExpect(jsonPath("$.flowCountingEnabled").value(true));
        assertThat(jdbc.queryForObject("select flow_counting_enabled from configuration.accesses where id = ?",
                Boolean.class, accessId)).isTrue();

        send(adminId, patch("/api/v1/accesses/{id}", accessId), "{\"name\": \"South gate\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Access name already exists in this parking lot."));
        send(operatorId, patch("/api/v1/accesses/{id}", accessId), "{\"flowCountingEnabled\": false}")
                .andExpect(status().isForbidden());
        send(otherAdminId, patch("/api/v1/accesses/{id}", accessId), "{\"flowCountingEnabled\": false}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Access not found."));
        send(adminId, put("/api/v1/parking-lots/{lot}/accesses/{id}/flow-counting", lotId, accessId),
                "{\"enabled\": false}")
                .andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("select flow_counting_enabled from configuration.accesses where id = ?",
                Boolean.class, accessId)).isTrue();
        mvc.perform(get("/api/v1/parking-lots/{id}/accesses", lotId).with(as(operatorId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.id == " + accessId + ")].flowCountingEnabled").value(true));
    }

    @Test
    void aLayoutWithoutSpacesCannotBePublished() throws Exception {
        send(adminId, post("/api/v1/parking-lots/{id}/layout/publications", lotId), "")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.message").value("The layout has no spaces to publish."));
        send(operatorId, post("/api/v1/parking-lots/{id}/layout/publications", lotId), "")
                .andExpect(status().isForbidden());

        assertThat(((Number) lotRow().get("layout_version")).intValue()).isZero();
        assertThat(lotRow().get("layout_published_at")).isNull();
    }

    @Test
    void publishingTheLayoutCreatesANewVersionThatTheAppRevalidatesWithItsETag() throws Exception {
        ResultActions zone = send(adminId, post("/api/v1/parking-lots/{id}/zones", lotId),
                "{\"name\": \"Block A\"}").andExpect(status().isCreated());
        long zoneId = idOf(zone);
        zone.andExpect(header().string(HttpHeaders.LOCATION, BASE + "/zones/" + zoneId));
        ResultActions level = send(adminId, post("/api/v1/zones/{id}/levels", zoneId),
                "{\"name\": \"Basement 1\"}").andExpect(status().isCreated());
        long levelId = idOf(level);
        level.andExpect(header().string(HttpHeaders.LOCATION, BASE + "/levels/" + levelId));
        ResultActions space = send(adminId, post("/api/v1/levels/{id}/spaces", levelId),
                "{\"label\": \"A01\", \"posX\": 12.5, \"posY\": 4.0}").andExpect(status().isCreated());
        long spaceId = idOf(space);
        space.andExpect(header().string(HttpHeaders.LOCATION, BASE + "/spaces/" + spaceId));
        long accessId = idOf(send(adminId, post("/api/v1/parking-lots/{id}/accesses", lotId),
                "{\"name\": \"North gate\", \"type\": \"ENTRY\", \"flowCountingEnabled\": true}"));

        mvc.perform(get("/api/v1/parking-lots/{id}/layout", lotId).with(as(driverId)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"0\""))
                .andExpect(jsonPath("$.layoutVersion").value(0));

        send(adminId, post("/api/v1/parking-lots/{id}/layout/publications", lotId), "")
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, BASE + "/parking-lots/" + lotId + "/layout"))
                .andExpect(header().string(HttpHeaders.ETAG, "\"1\""))
                .andExpect(jsonPath("$.parkingLotId").value(lotId))
                .andExpect(jsonPath("$.layoutVersion").value(1))
                .andExpect(jsonPath("$.publishedAt").isNotEmpty());
        assertThat(((Number) lotRow().get("layout_version")).intValue()).isEqualTo(1);
        assertThat(lotRow().get("layout_published_at")).isNotNull();

        mvc.perform(get("/api/v1/parking-lots/{id}/layout", lotId).with(as(driverId))
                        .header(HttpHeaders.IF_NONE_MATCH, "\"0\""))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"1\""))
                .andExpect(jsonPath("$.parkingLotId").value(lotId))
                .andExpect(jsonPath("$.layoutVersion").value(1))
                .andExpect(jsonPath("$.zones[0].zoneId").value(zoneId))
                .andExpect(jsonPath("$.zones[0].name").value("Block A"))
                .andExpect(jsonPath("$.zones[0].capacity").value(1))
                .andExpect(jsonPath("$.zones[0].levels[0].levelId").value(levelId))
                .andExpect(jsonPath("$.zones[0].levels[0].name").value("Basement 1"))
                .andExpect(jsonPath("$.zones[0].levels[0].spaces[0].spaceId").value(spaceId))
                .andExpect(jsonPath("$.zones[0].levels[0].spaces[0].label").value("A01"))
                .andExpect(jsonPath("$.zones[0].levels[0].spaces[0].x").value(12.5))
                .andExpect(jsonPath("$.zones[0].levels[0].spaces[0].y").value(4.0))
                .andExpect(jsonPath("$.zones[0].levels[0].spaces[0].status").doesNotExist())
                .andExpect(jsonPath("$.accesses[0].accessId").value(accessId))
                .andExpect(jsonPath("$.accesses[0].name").value("North gate"))
                .andExpect(jsonPath("$.accesses[0].type").value("ENTRY"))
                .andExpect(jsonPath("$.accesses[0].flowCountingEnabled").value(true));

        mvc.perform(get("/api/v1/parking-lots/{id}/layout", lotId).with(as(driverId))
                        .header(HttpHeaders.IF_NONE_MATCH, "\"1\""))
                .andExpect(status().isNotModified())
                .andExpect(header().string(HttpHeaders.ETAG, "\"1\""))
                .andExpect(content().string(""));
        mvc.perform(get("/api/v1/parking-lots/{id}/layout", lotId).with(as(otherAdminId)))
                .andExpect(status().isNotFound());
    }

    @Test
    void anAdministratorEditsASpaceWithAPartialUpdate() throws Exception {
        long levelId = aLevel();
        long spaceId = aSpace(levelId, "A01");

        send(adminId, patch("/api/v1/spaces/{id}", spaceId), "{\"label\": \"A02\", \"type\": \"ACCESSIBLE\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(spaceId))
                .andExpect(jsonPath("$.levelId").value(levelId))
                .andExpect(jsonPath("$.label").value("A02"))
                .andExpect(jsonPath("$.type").value("ACCESSIBLE"))
                .andExpect(jsonPath("$.posX").value(12.5))
                .andExpect(jsonPath("$.status").value("UNKNOWN"))
                .andExpect(jsonPath("$.active").value(true));

        Map<String, Object> row = spaceRow(spaceId);
        assertThat(row.get("label")).isEqualTo("A02");
        assertThat(row.get("type")).isEqualTo("ACCESSIBLE");
        assertThat(row.get("active")).isEqualTo(true);
        mvc.perform(get("/api/v1/levels/{id}/spaces", levelId).with(as(operatorId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].label").value("A02"))
                .andExpect(jsonPath("$[0].type").value("ACCESSIBLE"));
        assertThat(((Number) lotRow().get("layout_version")).intValue()).isZero();
    }

    @Test
    void anAdministratorDisablesASpace() throws Exception {
        long levelId = aLevel();
        long spaceId = aSpace(levelId, "A01");

        send(adminId, patch("/api/v1/spaces/{id}", spaceId), "{\"active\": false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(spaceId))
                .andExpect(jsonPath("$.label").value("A01"))
                .andExpect(jsonPath("$.type").value("STANDARD"))
                .andExpect(jsonPath("$.active").value(false));

        assertThat(spaceRow(spaceId).get("active")).isEqualTo(false);
        mvc.perform(get("/api/v1/levels/{id}/spaces", levelId).with(as(operatorId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(spaceId))
                .andExpect(jsonPath("$[0].active").value(false));
        assertThat(((Number) lotRow().get("layout_version")).intValue()).isZero();
    }

    @Test
    void aSpaceUpdateOfAnUnknownSpaceAnswersNotFound() throws Exception {
        send(adminId, patch("/api/v1/spaces/{id}", Long.MAX_VALUE), "{\"active\": false}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Space not found."));
    }

    @Test
    void onlyAnAdministratorOfTheInstitutionUpdatesASpace() throws Exception {
        long spaceId = aSpace(aLevel(), "A01");

        send(operatorId, patch("/api/v1/spaces/{id}", spaceId), "{\"active\": false}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        send(otherAdminId, patch("/api/v1/spaces/{id}", spaceId), "{\"active\": false}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Space not found."));

        assertThat(spaceRow(spaceId).get("active")).isEqualTo(true);
    }

    @Test
    void aSpaceUpdateWithoutFieldsIsRejected() throws Exception {
        long spaceId = aSpace(aLevel(), "A01");

        send(adminId, patch("/api/v1/spaces/{id}", spaceId), "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Send at least one of label, type or active."));

        Map<String, Object> row = spaceRow(spaceId);
        assertThat(row.get("label")).isEqualTo("A01");
        assertThat(row.get("active")).isEqualTo(true);
    }

    @Test
    void publishingWithTheCurrentBaseVersionCreatesTheNextVersion() throws Exception {
        aSpace(aLevel(), "A01");

        send(adminId, post("/api/v1/parking-lots/{id}/layout/publications", lotId), "{\"baseVersion\": 0}")
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.ETAG, "\"1\""))
                .andExpect(jsonPath("$.layoutVersion").value(1));

        assertThat(((Number) lotRow().get("layout_version")).intValue()).isEqualTo(1);
    }

    @Test
    void publishingWithAStaleBaseVersionAnswersConflictAndChangesNothing() throws Exception {
        aSpace(aLevel(), "A01");
        send(adminId, post("/api/v1/parking-lots/{id}/layout/publications", lotId), "{\"baseVersion\": 0}")
                .andExpect(status().isCreated());
        Object publishedAt = lotRow().get("layout_published_at");

        send(adminId, post("/api/v1/parking-lots/{id}/layout/publications", lotId), "{\"baseVersion\": 0}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(
                        "The layout changed: version 0 is no longer the current version."));

        assertThat(((Number) lotRow().get("layout_version")).intValue()).isEqualTo(1);
        assertThat(lotRow().get("layout_published_at")).isEqualTo(publishedAt);
    }

    /** Two publications from the same base race past the service check; the update keeps only one. */
    @Test
    void theBaseVersionIsCheckedInsideTheAtomicUpdate() {
        jdbc.update("update configuration.parking_lots set layout_version = 3 where id = ?", lotId);

        assertThat(lots.publishLayout(lotId, 3, Instant.now()).getLayoutVersion()).isEqualTo(4);
        assertThatThrownBy(() -> lots.publishLayout(lotId, 3, Instant.now()))
                .isInstanceOf(LayoutVersionConflictException.class)
                .hasMessage("The layout changed: version 3 is no longer the current version.");

        assertThat(((Number) lotRow().get("layout_version")).intValue()).isEqualTo(4);
    }

    @Test
    void aCalendarEventAnswersWithItsLocation() throws Exception {
        ResultActions event = send(adminId, post("/api/v1/calendar-events"), """
                {"parkingLotId": %d, "name": "Graduation", "startAt": "2030-03-01T14:00:00Z",
                 "endAt": "2030-03-01T18:00:00Z", "type": "CAMPUS_EVENT", "impact": "HIGH"}
                """.formatted(lotId))
                .andExpect(status().isCreated());
        event.andExpect(header().string(HttpHeaders.LOCATION, BASE + "/calendar-events/" + idOf(event)));
    }

    private ResultActions send(long userId, MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.with(as(userId)).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static RequestPostProcessor as(long userId) {
        return jwt().jwt(token -> token.subject(String.valueOf(userId)));
    }

    private static long idOf(ResultActions response) throws Exception {
        return ((Number) JsonPath.read(response.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private long aLevel() throws Exception {
        long zoneId = idOf(send(adminId, post("/api/v1/parking-lots/{id}/zones", lotId), "{\"name\": \"Block A\"}")
                .andExpect(status().isCreated()));
        return idOf(send(adminId, post("/api/v1/zones/{id}/levels", zoneId), "{\"name\": \"Basement 1\"}")
                .andExpect(status().isCreated()));
    }

    private long aSpace(long levelId, String label) throws Exception {
        return idOf(send(adminId, post("/api/v1/levels/{id}/spaces", levelId),
                "{\"label\": \"" + label + "\", \"posX\": 12.5, \"posY\": 4.0}")
                .andExpect(status().isCreated()));
    }

    private Map<String, Object> spaceRow(long spaceId) {
        return jdbc.queryForMap("select * from configuration.spaces where id = ?", spaceId);
    }

    private Map<String, Object> lotRow() {
        return jdbc.queryForMap("select * from configuration.parking_lots where id = ?", lotId);
    }

    private long institution(String name) {
        return jdbc.queryForObject("insert into iam.institutions (name) values (?) returning id", Long.class, name);
    }

    private long user(long institutionId, String role, String email) {
        return jdbc.queryForObject("insert into iam.users (institution_id, role, email, status) "
                + "values (?, ?, ?, 'ACTIVE') returning id", Long.class, institutionId, role, email);
    }
}
