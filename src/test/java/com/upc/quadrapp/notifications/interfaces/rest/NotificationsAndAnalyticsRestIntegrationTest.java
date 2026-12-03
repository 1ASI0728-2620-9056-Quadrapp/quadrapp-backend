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

import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneId;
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
    void aDriverSubscribesAndDeletesASlot() throws Exception {
        String body = "{\"lotId\": %d, \"days\": [3, 1], \"from\": \"07:00\", \"to\": \"09:30\"}".formatted(own.parkingLotId);
        var response = mvc.perform(json(post("/api/v1/notification-subscriptions"), body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lotId").value(own.parkingLotId))
                .andExpect(jsonPath("$.days[0]").value(1))
                .andExpect(jsonPath("$.days[1]").value(3))
                .andExpect(jsonPath("$.from").value("07:00"))
                .andExpect(jsonPath("$.to").value("09:30"))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse();
        long id = Long.parseLong(response.getContentAsString().replaceAll(".*\"id\":(\\d+).*", "$1"));
        assertThat(response.getHeader("Location")).endsWith("/api/v1/notification-subscriptions/" + id);

        mvc.perform(json(post("/api/v1/notification-subscriptions"), body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.slot[0]").value("duplicate"));
        mvc.perform(authenticated(get("/api/v1/notification-subscriptions")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(authenticated(delete("/api/v1/notification-subscriptions/{id}", id)))
                .andExpect(status().isNoContent());
        mvc.perform(authenticated(get("/api/v1/notification-subscriptions")))
                .andExpect(jsonPath("$.length()").value(0));
        assertThat(jdbc.queryForObject("select count(*) from notifications.alert_subscriptions where id = ?",
                Long.class, id)).isZero();
    }

    @Test
    void aSubscriptionIsNotPatchedButDeletedAndCreatedAgain() throws Exception {
        String body = "{\"lotId\": %d, \"days\": [2], \"from\": \"08:00\", \"to\": \"10:00\"}".formatted(own.parkingLotId);
        String created = mvc.perform(json(post("/api/v1/notification-subscriptions"), body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(created.replaceAll(".*\"id\":(\\d+).*", "$1"));

        mvc.perform(json(patch("/api/v1/notification-subscriptions/{id}", id), "{\"active\": false}"))
                .andExpect(status().isMethodNotAllowed());

        assertThat(jdbc.queryForObject("select active from notifications.alert_subscriptions where id = ?",
                Boolean.class, id)).isTrue();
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
    void aTokenMovesToTheLastUserAndIsDeletedIdempotently() throws Exception {
        String token = "fcm-" + UUID.randomUUID();
        mvc.perform(json(post("/api/v1/device-tokens"), "{\"token\": \"%s\", \"platform\": \"ANDROID\"}".formatted(token)))
                .andExpect(status().isNoContent());
        when(currentUser.requireAuthenticatedUserId()).thenReturn(own.userId);
        mvc.perform(json(post("/api/v1/device-tokens"), "{\"token\": \"%s\", \"platform\": \"ANDROID\"}".formatted(token)))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select user_id from notifications.device_tokens where token = ?", Long.class, token))
                .isEqualTo(own.userId);

        mvc.perform(authenticated(delete("/api/v1/device-tokens/{token}", token)))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from notifications.device_tokens where token = ?", Long.class, token))
                .isZero();
        mvc.perform(authenticated(delete("/api/v1/device-tokens/{token}", token)))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from notifications.device_tokens where token = ?", Long.class, token))
                .isZero();
    }

    @Test
    void theOldUnregisterActionIsGone() throws Exception {
        String token = "fcm-" + UUID.randomUUID();
        mvc.perform(json(post("/api/v1/device-tokens"), "{\"token\": \"%s\", \"platform\": \"IOS\"}".formatted(token)))
                .andExpect(status().isNoContent());

        mvc.perform(json(post("/api/v1/device-tokens/unregister"), "{\"token\": \"%s\"}".formatted(token)))
                .andExpect(status().isMethodNotAllowed());

        assertThat(jdbc.queryForObject("select count(*) from notifications.device_tokens where token = ?", Long.class, token))
                .isOne();
    }

    @Test
    void analyticsIsForTheParkingStaffOnly() throws Exception {
        Instant to = Instant.now().truncatedTo(ChronoUnit.HOURS);
        Instant from = to.minus(7, ChronoUnit.DAYS);

        mvc.perform(authenticated(get("/api/v1/analytics/occupancy")
                        .param("parkingLotId", String.valueOf(own.parkingLotId))
                        .param("from", from.toString()).param("to", to.toString())))
                .andExpect(status().isForbidden());

        when(currentUser.requireAuthenticatedUserId()).thenReturn(own.userId);
        mvc.perform(authenticated(get("/api/v1/analytics/occupancy")
                        .param("parkingLotId", String.valueOf(own.parkingLotId))
                        .param("from", from.toString()).param("to", to.toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.granularity").value("HOUR"))
                .andExpect(jsonPath("$.hasData").value(false));
        mvc.perform(authenticated(get("/api/v1/analytics/peak-hours")
                        .param("parkingLotId", String.valueOf(own.parkingLotId))
                        .param("from", from.toString()).param("to", to.toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sufficientData").value(false));
        mvc.perform(authenticated(get("/api/v1/analytics/prediction-accuracy")
                        .param("parkingLotId", String.valueOf(own.parkingLotId))
                        .param("from", from.toString()).param("to", to.toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accuracyMarginPct").value(5))
                .andExpect(jsonPath("$.computable").value(false));
        mvc.perform(authenticated(get("/api/v1/analytics/occupancy")
                        .param("parkingLotId", String.valueOf(own.parkingLotId))
                        .param("from", to.toString()).param("to", from.toString())))
                .andExpect(status().isBadRequest());
        mvc.perform(authenticated(get("/api/v1/analytics/occupancy")
                        .param("parkingLotId", String.valueOf(other.parkingLotId))
                        .param("from", from.toString()).param("to", to.toString())))
                .andExpect(status().isNotFound());
        mvc.perform(authenticated(get("/api/v1/analytics/occupancy")
                        .param("lotId", String.valueOf(own.parkingLotId))
                        .param("from", from.toString()).param("to", to.toString())))
                .andExpect(status().isBadRequest());
        for (String removed : new String[]{"/api/v1/analytics/peaks", "/api/v1/analytics/accuracy"}) {
            mvc.perform(authenticated(get(removed)
                            .param("parkingLotId", String.valueOf(own.parkingLotId))
                            .param("from", from.toString()).param("to", to.toString())))
                    .andExpect(status().isNotFound());
        }
    }

    @Test
    void demandPatternsAverageTheOccupancyByWeekdayAndHour() throws Exception {
        ZoneId lima = ZoneId.of("America/Lima");
        Instant to = Instant.now().truncatedTo(ChronoUnit.HOURS);
        Instant from = to.minus(7, ChronoUnit.DAYS);
        // 10:00 and 11:00 local time of the same day, two days ago.
        Instant busyHour = to.atZone(lima).truncatedTo(ChronoUnit.DAYS).minusDays(2).withHour(10).toInstant();
        Instant quietHour = busyHour.plus(1, ChronoUnit.HOURS);
        snapshot(own, busyHour.plus(10, ChronoUnit.MINUTES), 1, 1);
        snapshot(own, busyHour.plus(20, ChronoUnit.MINUTES), 0, 2);
        snapshot(own, quietHour.plus(5, ChronoUnit.MINUTES), 2, 0);
        long snapshots = jdbc.queryForObject("select count(*) from occupancy.occupancy_snapshots", Long.class);
        var busy = busyHour.atZone(lima);
        var quiet = quietHour.atZone(lima);

        mvc.perform(authenticated(demandPatterns(own.parkingLotId, from, to)))
                .andExpect(status().isForbidden());

        when(currentUser.requireAuthenticatedUserId()).thenReturn(own.userId);
        mvc.perform(authenticated(demandPatterns(own.parkingLotId, from, to)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parkingLotId").value(own.parkingLotId))
                .andExpect(jsonPath("$.timeZone").value("America/Lima"))
                .andExpect(jsonPath("$.daysWithData").value(1))
                .andExpect(jsonPath("$.patterns.length()").value(2))
                .andExpect(jsonPath("$.patterns[0].dayOfWeek").value(busy.getDayOfWeek().name()))
                .andExpect(jsonPath("$.patterns[0].hour").value(busy.getHour()))
                .andExpect(jsonPath("$.patterns[0].averageOccupancyPct").value(75.0))
                .andExpect(jsonPath("$.patterns[0].daysWithData").value(1))
                .andExpect(jsonPath("$.patterns[1].dayOfWeek").value(quiet.getDayOfWeek().name()))
                .andExpect(jsonPath("$.patterns[1].hour").value(quiet.getHour()))
                .andExpect(jsonPath("$.patterns[1].averageOccupancyPct").value(0.0));
        mvc.perform(authenticated(demandPatterns(own.parkingLotId, from, to).param("zoneId", String.valueOf(own.zoneId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zoneId").value(own.zoneId))
                .andExpect(jsonPath("$.patterns.length()").value(2));
        mvc.perform(authenticated(demandPatterns(own.parkingLotId, from, to).param("zoneId", String.valueOf(other.zoneId))))
                .andExpect(status().isNotFound());
        mvc.perform(authenticated(demandPatterns(other.parkingLotId, from, to)))
                .andExpect(status().isNotFound());
        mvc.perform(authenticated(demandPatterns(own.parkingLotId, to, from)))
                .andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("select count(*) from occupancy.occupancy_snapshots", Long.class))
                .isEqualTo(snapshots);
    }

    private static MockHttpServletRequestBuilder demandPatterns(long parkingLotId, Instant from, Instant to) {
        return get("/api/v1/analytics/demand-patterns")
                .param("parkingLotId", String.valueOf(parkingLotId))
                .param("from", from.toString()).param("to", to.toString());
    }

    private void snapshot(OccupancyTestLayout lot, Instant takenAt, int free, int occupied) {
        jdbc.update("insert into occupancy.occupancy_snapshots (parking_lot_id, zone_id, taken_at, total_spaces, "
                        + "free_count, occupied_count, unknown_count) values (?, ?, ?, ?, ?, ?, 0)",
                lot.parkingLotId, lot.zoneId, Timestamp.from(takenAt), free + occupied, free, occupied);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return authenticated(request).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static MockHttpServletRequestBuilder authenticated(MockHttpServletRequestBuilder request) {
        return request.with(jwt());
    }
}
