package com.upc.quadrapp.analytics.interfaces.rest;

import com.upc.quadrapp.analytics.application.internal.outboundservices.mail.ReportDeliveryService;
import com.upc.quadrapp.iam.application.internal.outboundservices.security.CurrentUserService;
import com.upc.quadrapp.occupancy.OccupancyTestLayout;
import com.upc.quadrapp.support.QuadrappIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The parking staff exports an analytics report: the CSV goes by email to the requester, with one
 * block per requested section, and the answer only reveals the masked address it was sent to.
 */
@QuadrappIntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"quadrapp.scheduling.enabled=false", "quadrapp.events.retry.min-age=PT0S"})
class AnalyticsReportRestIntegrationTest {

    private static final String REPORTS = "/api/v1/analytics/reports";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private CurrentUserService currentUser;

    @MockitoBean
    private ReportDeliveryService delivery;

    private OccupancyTestLayout own;
    private OccupancyTestLayout other;
    private String operatorEmail;
    private Instant from;
    private Instant to;

    @BeforeEach
    void twoInstitutions() {
        own = OccupancyTestLayout.create(jdbc, 3, 10);
        other = OccupancyTestLayout.create(jdbc, 2, 10);
        operatorEmail = jdbc.queryForObject("select email from iam.users where id = ?", String.class, own.userId);
        when(currentUser.requireAuthenticatedUserId()).thenReturn(own.userId);
        to = Instant.now().truncatedTo(ChronoUnit.HOURS);
        from = to.minus(7, ChronoUnit.DAYS);
    }

    @Test
    void theStaffReceivesTheCsvByEmailWithOneBlockPerRequestedSection() throws Exception {
        ZoneId lima = ZoneId.of("America/Lima");
        Instant busyHour = to.atZone(lima).truncatedTo(ChronoUnit.DAYS).minusDays(2).withHour(10).toInstant();
        jdbc.update("insert into occupancy.occupancy_snapshots (parking_lot_id, zone_id, taken_at, total_spaces, "
                        + "free_count, occupied_count, unknown_count) values (?, ?, ?, 2, 1, 1, 0)",
                own.parkingLotId, own.zoneId, Timestamp.from(busyHour.plus(10, ChronoUnit.MINUTES)));
        String masked = operatorEmail.charAt(0) + "***" + operatorEmail.substring(operatorEmail.indexOf('@'));

        mvc.perform(report(own.parkingLotId, from, to, "\"OCCUPANCY\", \"ACCURACY\", \"ALERTS\"", "CSV"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.sentTo").value(masked));

        var fileName = ArgumentCaptor.forClass(String.class);
        var csv = ArgumentCaptor.forClass(String.class);
        verify(delivery).send(eq(operatorEmail), fileName.capture(), csv.capture());
        assertThat(fileName.getValue()).endsWith(".csv");
        assertThat(csv.getValue().lines())
                .contains("OCCUPANCY", "ACCURACY", "ALERTS",
                        "start,averageOccupancyPct,peakOccupancyPct,samples",
                        "modelVersion,horizonMinutes,evaluatedForecasts,meanAbsoluteErrorPct,withinMarginPct",
                        "No alert history is available yet.");
        assertThat(csv.getValue()).contains(busyHour.atZone(lima).toLocalDateTime().toString() + ",50");

        clearInvocations(delivery);
        mvc.perform(report(own.parkingLotId, from, to, "\"ALERTS\"", "CSV"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.sentTo").value(masked));
        verify(delivery).send(eq(operatorEmail), fileName.capture(), csv.capture());
        assertThat(csv.getValue().lines()).contains("ALERTS").doesNotContain("OCCUPANCY", "ACCURACY");
    }

    @Test
    void pdfIsNotAvailableYet() throws Exception {
        mvc.perform(report(own.parkingLotId, from, to, "\"OCCUPANCY\"", "PDF"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value(containsString("Only CSV")));

        verifyNoInteractions(delivery);
    }

    @Test
    void anInvalidBodyIsRejected() throws Exception {
        mvc.perform(report(own.parkingLotId, to, from, "\"OCCUPANCY\"", "CSV"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("from must be before to."));
        mvc.perform(report(own.parkingLotId, from, from, "\"OCCUPANCY\"", "CSV"))
                .andExpect(status().isBadRequest());
        mvc.perform(report(own.parkingLotId, from, to, "", "CSV"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("sections must not be empty."));
        mvc.perform(report(own.parkingLotId, from, to, "\"PEAKS\"", "CSV"))
                .andExpect(status().isBadRequest());
        mvc.perform(json("{\"from\": \"%s\", \"to\": \"%s\", \"sections\": [\"OCCUPANCY\"], \"format\": \"CSV\"}"
                        .formatted(from, to)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("parkingLotId is required."));
        mvc.perform(json("{\"parkingLotId\": %d, \"from\": \"%s\", \"to\": \"%s\", \"sections\": [\"OCCUPANCY\"]}"
                        .formatted(own.parkingLotId, from, to)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("format is required."));

        verifyNoInteractions(delivery);
    }

    @Test
    void driversGet403AndLotsOfAnotherInstitutionReadAsMissing() throws Exception {
        long driver = jdbc.queryForObject("insert into iam.users (institution_id, role, email, status) "
                        + "values (?, 'DRIVER', ?, 'ACTIVE') returning id", Long.class, own.institutionId,
                "driver-" + UUID.randomUUID() + "@reports.test");

        mvc.perform(report(other.parkingLotId, from, to, "\"OCCUPANCY\"", "CSV"))
                .andExpect(status().isNotFound());
        mvc.perform(report(other.parkingLotId, from, to, "\"ALERTS\"", "CSV"))
                .andExpect(status().isNotFound());

        when(currentUser.requireAuthenticatedUserId()).thenReturn(driver);
        mvc.perform(report(own.parkingLotId, from, to, "\"OCCUPANCY\"", "CSV"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(delivery);
    }

    @Test
    void theOccupancyHistoryStillAnswersAsBefore() throws Exception {
        mvc.perform(get("/api/v1/analytics/occupancy").with(jwt())
                        .param("parkingLotId", String.valueOf(own.parkingLotId))
                        .param("from", from.toString()).param("to", to.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parkingLotId").value(own.parkingLotId))
                .andExpect(jsonPath("$.granularity").value("HOUR"))
                .andExpect(jsonPath("$.hasData").value(false));
    }

    private MockHttpServletRequestBuilder report(long parkingLotId, Instant from, Instant to, String sections,
                                                 String format) {
        return json("{\"parkingLotId\": %d, \"from\": \"%s\", \"to\": \"%s\", \"sections\": [%s], \"format\": \"%s\"}"
                .formatted(parkingLotId, from, to, sections, format));
    }

    private MockHttpServletRequestBuilder json(String body) {
        return post(REPORTS)
                .with(jwt().jwt(token -> token.claim("email", operatorEmail)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }
}
