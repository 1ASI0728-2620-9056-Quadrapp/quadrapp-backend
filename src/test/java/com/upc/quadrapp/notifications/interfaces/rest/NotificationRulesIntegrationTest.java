package com.upc.quadrapp.notifications.interfaces.rest;

import com.upc.quadrapp.iam.application.internal.outboundservices.security.CurrentUserService;
import com.upc.quadrapp.occupancy.OccupancyTestLayout;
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

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US40: the ADMIN of the institution configures, per parking lot, which alerts for the staff are
 * on and the minimum interval between two of them. Without a saved rule a type is on and has no
 * minimum interval; PUT replaces the whole set.
 */
@QuadrappIntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"quadrapp.scheduling.enabled=false", "quadrapp.events.retry.min-age=PT0S"})
class NotificationRulesIntegrationTest {

    private static final String RULES = "/api/v1/parking-lots/{id}/notification-rules";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private CurrentUserService currentUser;

    private OccupancyTestLayout own;
    private OccupancyTestLayout other;
    private long admin;

    @BeforeEach
    void twoInstitutions() {
        own = OccupancyTestLayout.create(jdbc, 2, 10);
        other = OccupancyTestLayout.create(jdbc, 2, 10);
        admin = user("ADMIN", own.institutionId);
        when(currentUser.requireAuthenticatedUserId()).thenReturn(admin);
    }

    @Test
    void withoutSavedRulesEveryStaffAlertIsOnWithoutMinimumInterval() throws Exception {
        rules(own.parkingLotId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parkingLotId").value(own.parkingLotId))
                .andExpect(jsonPath("$.rules.length()").value(2))
                .andExpect(jsonPath("$.rules[0].alertType").value("LIMITED_AVAILABILITY"))
                .andExpect(jsonPath("$.rules[0].enabled").value(true))
                .andExpect(jsonPath("$.rules[0].minIntervalMinutes").value(0))
                .andExpect(jsonPath("$.rules[1].alertType").value("STALE_DATA"))
                .andExpect(jsonPath("$.rules[1].enabled").value(true))
                .andExpect(jsonPath("$.rules[1].minIntervalMinutes").value(0));
        assertThat(savedRules(own.parkingLotId)).isEmpty();
    }

    @Test
    void theAdminReplacesTheWholeSetOfRules() throws Exception {
        replace(own.parkingLotId, """
                {"rules": [
                  {"alertType": "STALE_DATA", "enabled": true, "minIntervalMinutes": 15},
                  {"alertType": "LIMITED_AVAILABILITY", "enabled": false, "minIntervalMinutes": 15}
                ]}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parkingLotId").value(own.parkingLotId))
                .andExpect(jsonPath("$.rules[0].alertType").value("LIMITED_AVAILABILITY"))
                .andExpect(jsonPath("$.rules[0].enabled").value(false))
                .andExpect(jsonPath("$.rules[0].minIntervalMinutes").value(15))
                .andExpect(jsonPath("$.rules[1].alertType").value("STALE_DATA"))
                .andExpect(jsonPath("$.rules[1].minIntervalMinutes").value(15));
        assertThat(savedRules(own.parkingLotId)).containsExactly(
                Map.of("alert_type", "LIMITED_AVAILABILITY", "enabled", false, "min_interval_minutes", 15),
                Map.of("alert_type", "STALE_DATA", "enabled", true, "min_interval_minutes", 15));
        rules(own.parkingLotId)
                .andExpect(jsonPath("$.rules[0].enabled").value(false))
                .andExpect(jsonPath("$.rules[1].minIntervalMinutes").value(15));

        // A type left out of the body goes back to the default.
        replace(own.parkingLotId, """
                {"rules": [{"alertType": "STALE_DATA", "enabled": false, "minIntervalMinutes": 30}]}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rules[0].alertType").value("LIMITED_AVAILABILITY"))
                .andExpect(jsonPath("$.rules[0].enabled").value(true))
                .andExpect(jsonPath("$.rules[0].minIntervalMinutes").value(0))
                .andExpect(jsonPath("$.rules[1].enabled").value(false))
                .andExpect(jsonPath("$.rules[1].minIntervalMinutes").value(30));
        assertThat(savedRules(own.parkingLotId)).containsExactly(
                Map.of("alert_type", "STALE_DATA", "enabled", false, "min_interval_minutes", 30));
    }

    @Test
    void anInvalidSetIsRejectedAndNothingChanges() throws Exception {
        replace(own.parkingLotId, """
                {"rules": [{"alertType": "STALE_DATA", "enabled": false, "minIntervalMinutes": 10}]}""")
                .andExpect(status().isOk());

        for (String body : new String[]{
                "{\"rules\": [{\"alertType\": \"STALE_DATA\", \"enabled\": true, \"minIntervalMinutes\": -1}]}",
                "{\"rules\": [{\"alertType\": \"STALE_DATA\", \"enabled\": true, \"minIntervalMinutes\": 1441}]}",
                "{\"rules\": [{\"alertType\": \"STALE_DATA\", \"enabled\": true}]}",
                "{\"rules\": [{\"alertType\": \"STALE_DATA\", \"minIntervalMinutes\": 5}]}",
                "{\"rules\": [{\"alertType\": \"SATURATION\", \"enabled\": true, \"minIntervalMinutes\": 5}]}",
                "{\"rules\": [{\"enabled\": true, \"minIntervalMinutes\": 5}]}",
                "{\"rules\": [{\"alertType\": \"STALE_DATA\", \"enabled\": true, \"minIntervalMinutes\": 5}, "
                        + "{\"alertType\": \"STALE_DATA\", \"enabled\": false, \"minIntervalMinutes\": 5}]}",
                "{}"}) {
            replace(own.parkingLotId, body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").isNotEmpty());
        }
        replace(own.parkingLotId, "{\"rules\": [{\"alertType\": \"STALE_DATA\", \"enabled\": true, \"minIntervalMinutes\": -1}]}")
                .andExpect(jsonPath("$.errors.minIntervalMinutes[0]").value("minIntervalMinutes must be between 0 and 1440."));

        assertThat(savedRules(own.parkingLotId)).containsExactly(
                Map.of("alert_type", "STALE_DATA", "enabled", false, "min_interval_minutes", 10));
    }

    @Test
    void onlyTheAdminOfTheInstitutionReadsOrChangesTheRules() throws Exception {
        String body = "{\"rules\": [{\"alertType\": \"STALE_DATA\", \"enabled\": false, \"minIntervalMinutes\": 5}]}";
        for (long user : new long[]{own.userId, user("DRIVER", own.institutionId)}) {
            when(currentUser.requireAuthenticatedUserId()).thenReturn(user);
            rules(own.parkingLotId)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value("You do not have permission for this operation."));
            replace(own.parkingLotId, body).andExpect(status().isForbidden());
        }

        when(currentUser.requireAuthenticatedUserId()).thenReturn(admin);
        rules(other.parkingLotId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Parking lot not found."));
        replace(other.parkingLotId, body).andExpect(status().isNotFound());
        rules(Long.MAX_VALUE).andExpect(status().isNotFound());

        assertThat(savedRules(own.parkingLotId)).isEmpty();
        assertThat(savedRules(other.parkingLotId)).isEmpty();
    }

    private ResultActions rules(long parkingLotId) throws Exception {
        return mvc.perform(get(RULES, parkingLotId).with(jwt()));
    }

    private ResultActions replace(long parkingLotId, String body) throws Exception {
        return mvc.perform(put(RULES, parkingLotId).with(jwt()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private List<Map<String, Object>> savedRules(long parkingLotId) {
        return jdbc.queryForList("select alert_type, enabled, min_interval_minutes from notifications.notification_rules "
                + "where parking_lot_id = ? order by alert_type", parkingLotId);
    }

    private long user(String role, long institutionId) {
        return jdbc.queryForObject("insert into iam.users (institution_id, role, email, status) "
                + "values (?, ?, ?, 'ACTIVE') returning id", Long.class, institutionId, role,
                role.toLowerCase() + "-" + UUID.randomUUID() + "@rules.test");
    }
}
