package com.upc.quadrapp.iam.interfaces.rest;

import com.upc.quadrapp.iam.application.internal.outboundservices.mail.InvitationDeliveryService;
import com.upc.quadrapp.support.QuadrappIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The IAM REST contract of the report (5.1): the role of a user is changed with a partial update
 * of the user, every creation answers 201 with the {@code Location} of the created resource, and
 * the routes the contract removed no longer exist.
 */
@QuadrappIntegrationTest
@AutoConfigureMockMvc
class IamRestContractIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private InvitationDeliveryService delivery;

    private String suffix;
    private long institutionId;
    private long otherInstitutionId;
    private long adminId;
    private long operatorId;
    private long otherAdminId;
    private long platformAdminId;

    @BeforeEach
    void twoInstitutions() {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        institutionId = institution("Own " + suffix);
        otherInstitutionId = institution("Other " + suffix);
        adminId = user(institutionId, "ADMIN", "admin@own-" + suffix + ".test");
        operatorId = user(institutionId, "OPERATOR", "ops@own-" + suffix + ".test");
        otherAdminId = user(otherInstitutionId, "ADMIN", "admin@other-" + suffix + ".test");
        platformAdminId = jdbc.queryForObject("insert into iam.users (role, email, status) "
                + "values ('PLATFORM_ADMIN', ?, 'ACTIVE') returning id", Long.class, "platform@" + suffix + ".test");
    }

    @Test
    void anAdministratorChangesTheRoleOfAUserOfItsInstitutionAndItsSessionsAreRevoked() throws Exception {
        long refreshTokenId = jdbc.queryForObject("insert into iam.refresh_tokens (user_id, token_hash, expires_at, "
                + "family_id) values (?, ?, now() + interval '1 day', gen_random_uuid()) returning id",
                Long.class, operatorId, "hash-" + suffix);

        changeRole(adminId, operatorId, "ADMIN")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(operatorId))
                .andExpect(jsonPath("$.institutionId").value(institutionId))
                .andExpect(jsonPath("$.role").value("ADMIN"));

        assertThat(roleOf(operatorId)).isEqualTo("ADMIN");
        assertThat(jdbc.queryForObject("select revoked_at is not null from iam.refresh_tokens where id = ?",
                Boolean.class, refreshTokenId)).isTrue();
    }

    @Test
    void aPlatformAdministratorChangesTheRoleOfAnyInstitutionalUser() throws Exception {
        changeRole(platformAdminId, adminId, "OPERATOR")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("OPERATOR"));

        assertThat(roleOf(adminId)).isEqualTo("OPERATOR");
    }

    @Test
    void anOperatorCannotChangeRoles() throws Exception {
        changeRole(operatorId, adminId, "OPERATOR")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have permission to perform this operation."));

        assertThat(roleOf(adminId)).isEqualTo("ADMIN");
    }

    @Test
    void aUserOfAnotherInstitutionLooksMissingAndKeepsItsRole() throws Exception {
        changeRole(otherAdminId, operatorId, "ADMIN")
                .andExpect(status().isNotFound());
        changeRole(adminId, Long.MAX_VALUE, "ADMIN")
                .andExpect(status().isNotFound());

        assertThat(roleOf(operatorId)).isEqualTo("OPERATOR");
    }

    @Test
    void onlyTheRolesAssignableByInvitationCanBeAssigned() throws Exception {
        changeRole(adminId, operatorId, "PLATFORM_ADMIN")
                .andExpect(status().isBadRequest());
        changeRole(adminId, operatorId, "DRIVER")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("role: must be ADMIN or OPERATOR"));
        mvc.perform(json(patch("/api/v1/iam/users/{userId}", operatorId), "{}").with(as(adminId)))
                .andExpect(status().isBadRequest());

        assertThat(roleOf(operatorId)).isEqualTo("OPERATOR");
    }

    @Test
    void theRemovedRoutesNoLongerExist() throws Exception {
        mvc.perform(json(put("/api/v1/iam/users/{userId}/notification-preferences", adminId), """
                        {"pushEnabled": false, "saturationAlerts": true, "lowArrivalAlerts": true,
                         "staleDataAlerts": true, "eventAlerts": false}
                        """).with(as(adminId)))
                .andExpect(status().isNotFound());
        mvc.perform(json(put("/api/v1/iam/users/{userId}/role", operatorId), "{\"role\": \"ADMIN\"}")
                        .with(as(adminId)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/.well-known/jwks.json").with(as(adminId)))
                .andExpect(status().isNotFound());

        assertThat(roleOf(operatorId)).isEqualTo("OPERATOR");
    }

    @Test
    void institutionsDomainsAndOnboardingsAnswerWithTheLocationOfTheCreatedResource() throws Exception {
        ResultActions institution = mvc.perform(json(post("/api/v1/iam/institutions"),
                        "{\"name\": \"Created " + suffix + "\"}").with(as(platformAdminId)))
                .andExpect(status().isCreated());
        long createdId = idOf(institution);
        institution.andExpect(header().string("Location", "http://localhost/api/v1/iam/institutions/" + createdId));

        ResultActions domain = mvc.perform(json(post("/api/v1/iam/institutions/{id}/domains", createdId),
                        "{\"domain\": \"" + suffix + ".created.test\"}").with(as(platformAdminId)))
                .andExpect(status().isCreated());
        domain.andExpect(header().string("Location", "http://localhost/api/v1/iam/institutions/" + createdId
                + "/domains/" + idOf(domain)));

        ResultActions onboarding = mvc.perform(json(post("/api/v1/iam/institutions/onboardings"), """
                        {"name": "Onboarded %s", "domains": ["%s.onboarded.test"],
                         "adminEmail": "admin@%s.onboarded.test"}
                        """.formatted(suffix, suffix, suffix)).with(as(platformAdminId)))
                .andExpect(status().isCreated());
        onboarding.andExpect(header().string("Location",
                "http://localhost/api/v1/iam/institutions/" + idOf(onboarding)));
    }

    @Test
    void anInvitationAndItsAcceptanceAnswerWithTheLocationOfTheUser() throws Exception {
        String domain = suffix + ".invite.test";
        jdbc.update("insert into iam.institution_domains (institution_id, domain, verified_at) values (?, ?, now())",
                institutionId, domain);
        String email = "new@" + domain;

        ResultActions invitation = mvc.perform(json(post("/api/v1/iam/invitations"), """
                        {"institutionId": %d, "email": "%s", "role": "OPERATOR"}
                        """.formatted(institutionId, email)).with(as(adminId)))
                .andExpect(status().isCreated());
        long invitedId = idOf(invitation);
        invitation.andExpect(header().string("Location", "http://localhost/api/v1/iam/users/" + invitedId));

        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(delivery).send(eq(email), token.capture());

        mvc.perform(json(post("/api/v1/iam/invitation-acceptances"), """
                        {"invitationToken": "%s", "fullName": "Ana Torres"}
                        """.formatted(token.getValue())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/iam/users/" + invitedId))
                .andExpect(jsonPath("$.id").value(invitedId))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        assertThat(jdbc.queryForObject("select status from iam.users where id = ?", String.class, invitedId))
                .isEqualTo("ACTIVE");
    }

    private ResultActions changeRole(long actorId, long userId, String role) throws Exception {
        return mvc.perform(json(patch("/api/v1/iam/users/{userId}", userId), "{\"role\": \"" + role + "\"}")
                .with(as(actorId)));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static RequestPostProcessor as(long userId) {
        return jwt().jwt(token -> token.subject(String.valueOf(userId)));
    }

    private static long idOf(ResultActions response) throws Exception {
        return ((Number) com.jayway.jsonpath.JsonPath.read(
                response.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private String roleOf(long userId) {
        return jdbc.queryForObject("select role from iam.users where id = ?", String.class, userId);
    }

    private long institution(String name) {
        return jdbc.queryForObject("insert into iam.institutions (name) values (?) returning id", Long.class, name);
    }

    private long user(long institution, String role, String email) {
        return jdbc.queryForObject("insert into iam.users (institution_id, role, email, status) "
                + "values (?, ?, ?, 'ACTIVE') returning id", Long.class, institution, role, email);
    }
}
