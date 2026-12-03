package com.upc.quadrapp.prediction.interfaces.rest;

import com.upc.quadrapp.iam.application.internal.outboundservices.security.CurrentUserService;
import com.upc.quadrapp.occupancy.OccupancyTestLayout;
import com.upc.quadrapp.occupancy.domain.services.OccupancyCommandService;
import com.upc.quadrapp.support.QuadrappIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static com.upc.quadrapp.prediction.PredictionTestSupport.occupy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Next availability (US36, rules 16 and 17 of section 5.5): estimated only when no space is free,
 * from the exits of the lot's flow window, and never stored. The test lot has a 15-minute flow
 * window, so 3 exits give a central value of 5 minutes, widened to 2-8 by the range spread.
 */
@QuadrappIntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"quadrapp.scheduling.enabled=false", "quadrapp.events.retry.min-age=PT0S"})
class NextAvailabilityIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private OccupancyCommandService occupancy;

    @MockitoBean
    private CurrentUserService currentUser;

    private OccupancyTestLayout own;
    private OccupancyTestLayout other;

    @BeforeEach
    void lots() {
        own = OccupancyTestLayout.create(jdbc, 2, 10);
        other = OccupancyTestLayout.create(jdbc, 2, 10);
        when(currentUser.requireAuthenticatedUserId()).thenReturn(own.userId);
    }

    @Test
    void aLotWithFreeSpacesNeedsNoEstimate() throws Exception {
        occupy(occupancy, own, 0);

        nextAvailability(own.parkingLotId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.reason").value("HAS_FREE_SPACES"))
                .andExpect(jsonPath("$.minMinutes").doesNotExist())
                .andExpect(jsonPath("$.maxMinutes").doesNotExist())
                .andExpect(jsonPath("$.serverTime").isNotEmpty());
    }

    @Test
    void aFullLotWithoutExitsInTheWindowCannotBeEstimated() throws Exception {
        occupy(occupancy, own, 0, 1);
        exit(own, Instant.now().minusSeconds(20 * 60));

        nextAvailability(own.parkingLotId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.reason").value("NO_EXITS"))
                .andExpect(jsonPath("$.minMinutes").doesNotExist());
    }

    @Test
    void aFullLotWithExitsGetsARangeFromTheExitRateAndNothingIsStored() throws Exception {
        occupy(occupancy, own, 0, 1);
        for (int i = 1; i <= 3; i++) {
            exit(own, Instant.now().minusSeconds(60L * i));
        }
        long forecastsBefore = forecastRows(own.parkingLotId);

        nextAvailability(own.parkingLotId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.minMinutes").value(2))
                .andExpect(jsonPath("$.maxMinutes").value(8))
                .andExpect(jsonPath("$.reason").doesNotExist())
                .andExpect(jsonPath("$.serverTime").isNotEmpty());

        assertThat(forecastRows(own.parkingLotId)).isEqualTo(forecastsBefore);
    }

    @Test
    void aLotOfAnotherInstitutionAnswersLikeAMissingOne() throws Exception {
        nextAvailability(other.parkingLotId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Parking lot not found."));
        nextAvailability(Long.MAX_VALUE)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Parking lot not found."));
        mvc.perform(get("/api/v1/forecasts/{id}/next-availability", own.parkingLotId).with(jwt()))
                .andExpect(status().isNotFound());
    }

    private ResultActions nextAvailability(long parkingLotId) throws Exception {
        return mvc.perform(get("/api/v1/parking-lots/{id}/forecasts/next-availability", parkingLotId).with(jwt()));
    }

    private void exit(OccupancyTestLayout lot, Instant passedAt) {
        jdbc.update("insert into occupancy.vehicle_passages (event_id, tenant_id, parking_lot_id, access_point_id, "
                        + "direction, passed_at, recorded_at) values (?, ?, ?, ?, 'OUT', ?, now())",
                UUID.randomUUID().toString(), lot.institutionId, lot.parkingLotId, lot.accessId,
                Timestamp.from(passedAt));
    }

    private long forecastRows(long parkingLotId) {
        return jdbc.queryForObject("select count(*) from prediction.forecasts where lot_id = ?", Long.class, parkingLotId);
    }
}
