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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The Notifications API keeps the contract of the mobile app (subscriptions, preferences and
 * device tokens) and the Analytics API reads the occupancy history only for the parking staff.
 */
@QuadrappIntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"quadrapp.scheduling.enabled=false", "quadrapp.events.retry.min-age=PT0S"})
class NotificationsAndAnalyticsRestIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private CurrentUserService currentUser;

    private OccupancyTestLayout own;
    private OccupancyTestLayout other;
    private long driver;

    @BeforeEach
    void twoInstitutions() {
        own = OccupancyTestLayout.create(jdbc, 3, 10);
        other = OccupancyTestLayout.create(jdbc, 2, 10);
        driver = jdbc.queryForObject("insert into iam.users (institution_id, role, email, status) "
                + "values (?, 'DRIVER', ?, 'ACTIVE') returning id", Long.class, own.institutionId,
                "driver-" + UUID.randomUUID() + "@alerts.test");
        when(currentUser.requireAuthenticatedUserId()).thenReturn(driver);
    }

    @Test
    void aDriverSubscribesPausesResumesAndDeletesASlot() throws Exception {
        String body = "{\"lotId\": %d, \"days\": [3, 1], \"from\": \"07:00\", \"to\": \"09:30\"}".formatted(own.parkingLotId);
        String created = mvc.perform(json(post("/api/v1/notification-subscriptions"), body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lotId").value(own.parkingLotId))
                .andExpect(jsonPath("$.days[0]").value(1))
                .andExpect(jsonPath("$.days[1]").value(3))
                .andExpect(jsonPath("$.from").value("07:00"))
                .andExpect(jsonPath("$.to").value("09:30"))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(created.replaceAll(".*\"id\":(\\d+).*", "$1"));

        mvc.perform(json(post("/api/v1/notification-subscriptions"), body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.slot[0]").value("duplicate"));
        mvc.perform(json(patch("/api/v1/notification-subscriptions/{id}", id), "{\"active\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(authenticated(get("/api/v1/notification-subscriptions")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(authenticated(delete("/api/v1/notification-subscriptions/{id}", id)))
                .andExpect(status().isNoContent());
        mvc.perform(authenticated(get("/api/v1/notification-subscriptions")))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void invalidSlotsAndLotsOfAnotherInstitutionAreRejected() throws Exception {
        mvc.perform(json(post("/api/v1/notification-subscriptions"),
                        "{\"lotId\": %d, \"days\": [1], \"from\": \"10:00\", \"to\": \"09:00\"}".formatted(own.parkingLotId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.to").exists());
        mvc.perform(json(post("/api/v1/notification-subscriptions"),
                        "{\"lotId\": %d, \"days\": [8], \"from\": \"07:00\", \"to\": \"09:00\"}".formatted(own.parkingLotId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.days").exists());
        mvc.perform(json(post("/api/v1/notification-subscriptions"),
                        "{\"lotId\": %d, \"days\": [1], \"from\": \"07:00\", \"to\": \"09:00\"}".formatted(other.parkingLotId)))
                .andExpect(status().isNotFound());
    }

    @Test
    void preferencesStartWithTheDefaultsAndAreReplacedAsAWhole() throws Exception {
        mvc.perform(authenticated(get("/api/v1/notification-preferences")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pushEnabled").value(true))
                .andExpect(jsonPath("$.eventAlerts").value(false))
                .andExpect(jsonPath("$.locale").value("es-419"));
        String preferences = "{\"pushEnabled\": false, \"saturationAlerts\": true, \"lowArrivalAlerts\": false, "
                + "\"staleDataAlerts\": true, \"eventAlerts\": true, \"locale\": \"en-US\"}";
        mvc.perform(json(put("/api/v1/notification-preferences"), preferences))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pushEnabled").value(false))
                .andExpect(jsonPath("$.locale").value("en-US"));
        mvc.perform(authenticated(get("/api/v1/notification-preferences")))
                .andExpect(jsonPath("$.eventAlerts").value(true));
        mvc.perform(json(put("/api/v1/notification-preferences"), preferences.replace("en-US", "fr-FR")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aTokenMovesToTheLastUserAndCanBeUnregisteredWithoutASession() throws Exception {
        String token = "fcm-" + UUID.randomUUID();
        mvc.perform(json(post("/api/v1/device-tokens"), "{\"token\": \"%s\", \"platform\": \"ANDROID\"}".formatted(token)))
                .andExpect(status().isNoContent());
        when(currentUser.requireAuthenticatedUserId()).thenReturn(own.userId);
        mvc.perform(json(post("/api/v1/device-tokens"), "{\"token\": \"%s\", \"platform\": \"ANDROID\"}".formatted(token)))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select user_id from notifications.device_tokens where token = ?", Long.class, token))
                .isEqualTo(own.userId);

        mvc.perform(post("/api/v1/device-tokens/unregister").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\": \"%s\"}".formatted(token)))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/device-tokens/unregister").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\": \"%s\"}".formatted(token)))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from notifications.device_tokens where token = ?", Long.class, token))
                .isZero();
    }

    @Test
    void analyticsIsForTheParkingStaffOnly() throws Exception {
        Instant to = Instant.now().truncatedTo(ChronoUnit.HOURS);
        Instant from = to.minus(7, ChronoUnit.DAYS);

        mvc.perform(authenticated(get("/api/v1/analytics/occupancy")
                        .param("lotId", String.valueOf(own.parkingLotId))
                        .param("from", from.toString()).param("to", to.toString())))
                .andExpect(status().isForbidden());

        when(currentUser.requireAuthenticatedUserId()).thenReturn(own.userId);
        mvc.perform(authenticated(get("/api/v1/analytics/occupancy")
                        .param("lotId", String.valueOf(own.parkingLotId))
                        .param("from", from.toString()).param("to", to.toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.granularity").value("HOUR"))
                .andExpect(jsonPath("$.hasData").value(false));
        mvc.perform(authenticated(get("/api/v1/analytics/peaks")
                        .param("lotId", String.valueOf(own.parkingLotId))
                        .param("from", from.toString()).param("to", to.toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sufficientData").value(false));
        mvc.perform(authenticated(get("/api/v1/analytics/accuracy")
                        .param("lotId", String.valueOf(own.parkingLotId))
                        .param("from", from.toString()).param("to", to.toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accuracyMarginPct").value(5))
                .andExpect(jsonPath("$.computable").value(false));
        mvc.perform(authenticated(get("/api/v1/analytics/occupancy")
                        .param("lotId", String.valueOf(own.parkingLotId))
                        .param("from", to.toString()).param("to", from.toString())))
                .andExpect(status().isBadRequest());
        mvc.perform(authenticated(get("/api/v1/analytics/occupancy")
                        .param("lotId", String.valueOf(other.parkingLotId))
                        .param("from", from.toString()).param("to", to.toString())))
                .andExpect(status().isNotFound());
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return authenticated(request).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static MockHttpServletRequestBuilder authenticated(MockHttpServletRequestBuilder request) {
        return request.with(jwt());
    }
}
