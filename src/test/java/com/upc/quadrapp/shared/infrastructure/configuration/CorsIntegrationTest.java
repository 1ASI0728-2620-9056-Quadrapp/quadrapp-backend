package com.upc.quadrapp.shared.infrastructure.configuration;

import com.upc.quadrapp.support.QuadrappIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The browser origins allowed by CORS come from {@code quadrapp.cors.allowed-origins}
 * (environment variable {@code CORS_ALLOWED_ORIGINS}), so each deployment lists its own
 * web console and local development servers.
 */
@QuadrappIntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "quadrapp.scheduling.enabled=false",
        "quadrapp.cors.allowed-origins=https://console.quadrapp.test,http://localhost:5173"
})
class CorsIntegrationTest {

    private static final String REQUEST_OTP = "/api/v1/iam/auth/request-otp";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void preflightFromAConfiguredOriginIsAllowed() throws Exception {
        mockMvc.perform(options(REQUEST_OTP)
                        .header(HttpHeaders.ORIGIN, "https://console.quadrapp.test")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type,authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://console.quadrapp.test"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));
    }

    @Test
    void preflightFromEveryConfiguredOriginIsAllowed() throws Exception {
        mockMvc.perform(options(REQUEST_OTP)
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));
    }

    @Test
    void preflightFromAnUnlistedOriginIsRejected() throws Exception {
        mockMvc.perform(options(REQUEST_OTP)
                        .header(HttpHeaders.ORIGIN, "https://evil.example.com")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }
}
