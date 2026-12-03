package com.upc.quadrapp.iam.interfaces.rest;

import com.upc.quadrapp.iam.application.internal.outboundservices.mail.InvitationDeliveryService;
import com.upc.quadrapp.iam.application.internal.outboundservices.mail.OtpDeliveryService;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US30, scenario 2: an administrator retires an email domain of its institution with
 * {@code {"status": "RETIRED"}}. The domain stops enabling new accounts and leaves the list, the
 * accounts already verified on it keep signing in, and the domain can be claimed again.
 */
@QuadrappIntegrationTest
@AutoConfigureMockMvc
class RetireInstitutionDomainIntegrationTest {

    private static final String DOMAIN_PATH = "/api/v1/iam/institutions/{institutionId}/domains/{domainId}";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private InvitationDeliveryService invitationDelivery;

    @MockitoBean
    private OtpDeliveryService otpDelivery;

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
    void anAdministratorRetiresADomainOfItsInstitutionAndItLeavesTheList() throws Exception {
        String domain = suffix + ".retired.test";
        long domainId = verifiedDomain(institutionId, domain);

        changeDomainStatus(adminId, institutionId, domainId, "RETIRED")
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        assertThat(isRetired(domainId)).isTrue();
        mvc.perform(get("/api/v1/iam/institutions/{id}/domains", institutionId).with(as(adminId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + domainId + ")]").isEmpty())
                .andExpect(jsonPath("$[?(@.domain == '" + domain + "')]").isEmpty());
    }

    @Test
    void aPlatformAdministratorRetiresADomainOfAnyInstitution() throws Exception {
        long domainId = verifiedDomain(otherInstitutionId, suffix + ".platform-retired.test");

        changeDomainStatus(platformAdminId, otherInstitutionId, domainId, "RETIRED")
                .andExpect(status().isNoContent());

        assertThat(isRetired(domainId)).isTrue();
    }

    @Test
    void onlyAdministratorsOfTheInstitutionRetireItsDomains() throws Exception {
        long domainId = verifiedDomain(institutionId, suffix + ".kept.test");

        changeDomainStatus(operatorId, institutionId, domainId, "RETIRED")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have permission to perform this operation."));
        changeDomainStatus(otherAdminId, institutionId, domainId, "RETIRED")
                .andExpect(status().isForbidden());

        assertThat(isRetired(domainId)).isFalse();
    }

    @Test
    void anUnknownForeignOrAlreadyRetiredDomainAnswersNotFound() throws Exception {
        long foreignDomainId = verifiedDomain(otherInstitutionId, suffix + ".foreign.test");
        long domainId = verifiedDomain(institutionId, suffix + ".twice.test");
        changeDomainStatus(adminId, institutionId, domainId, "RETIRED")
                .andExpect(status().isNoContent());

        changeDomainStatus(adminId, institutionId, Long.MAX_VALUE, "RETIRED")
                .andExpect(status().isNotFound());
        changeDomainStatus(adminId, institutionId, foreignDomainId, "RETIRED")
                .andExpect(status().isNotFound());
        changeDomainStatus(adminId, institutionId, domainId, "RETIRED")
                .andExpect(status().isNotFound());
        changeDomainStatus(platformAdminId, institutionId, domainId, "VERIFIED")
                .andExpect(status().isNotFound());

        assertThat(isRetired(foreignDomainId)).isFalse();
    }

    @Test
    void aDomainStatusOtherThanVerifiedOrRetiredIsRejected() throws Exception {
        long domainId = verifiedDomain(institutionId, suffix + ".invalid-status.test");

        changeDomainStatus(adminId, institutionId, domainId, "DISABLED")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("status: must be VERIFIED or RETIRED"));

        assertThat(isRetired(domainId)).isFalse();
    }

    @Test
    void aPlatformAdministratorStillVerifiesADomainWithAPartialUpdate() throws Exception {
        long domainId = jdbc.queryForObject("insert into iam.institution_domains (institution_id, domain) "
                + "values (?, ?) returning id", Long.class, institutionId, suffix + ".to-verify.test");

        changeDomainStatus(platformAdminId, institutionId, domainId, "VERIFIED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(domainId))
                .andExpect(jsonPath("$.institutionId").value(institutionId))
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.verifiedBy").value(platformAdminId));

        assertThat(jdbc.queryForObject("select verified_by from iam.institution_domains where id = ?",
                Long.class, domainId)).isEqualTo(platformAdminId);
    }

    @Test
    void noOneCanBeInvitedWithAnEmailOfARetiredDomain() throws Exception {
        String domain = suffix + ".no-invites.test";
        long domainId = verifiedDomain(institutionId, domain);
        changeDomainStatus(adminId, institutionId, domainId, "RETIRED")
                .andExpect(status().isNoContent());

        String email = "new@" + domain;
        mvc.perform(json(post("/api/v1/iam/invitations"), """
                        {"institutionId": %d, "email": "%s", "role": "OPERATOR"}
                        """.formatted(institutionId, email)).with(as(adminId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Email domain is not registered."));

        verify(invitationDelivery, never()).send(eq(email), anyString());
        assertThat(jdbc.queryForObject("select count(*) from iam.users where email = ?", Integer.class, email))
                .isZero();
    }

    @Test
    void aRetiredDomainCanBeClaimedAgainAndEnablesNewAccountsOnceVerified() throws Exception {
        String domain = suffix + ".reclaimed.test";
        long retiredId = verifiedDomain(institutionId, domain);
        changeDomainStatus(adminId, institutionId, retiredId, "RETIRED")
                .andExpect(status().isNoContent());

        mvc.perform(json(post("/api/v1/iam/institutions/{id}/domains", otherInstitutionId),
                        "{\"domain\": \"" + domain + "\"}").with(as(otherAdminId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.institutionId").value(otherInstitutionId))
                .andExpect(jsonPath("$.domain").value(domain));
        long reclaimedId = idOf(mvc.perform(json(post("/api/v1/iam/institutions/{id}/domains", institutionId),
                        "{\"domain\": \"" + domain + "\"}").with(as(adminId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.institutionId").value(institutionId))
                .andExpect(jsonPath("$.verified").value(false)));
        assertThat(reclaimedId).isNotEqualTo(retiredId);

        changeDomainStatus(platformAdminId, institutionId, reclaimedId, "VERIFIED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true));

        String email = "student@" + domain;
        signIn(email)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.role").value("DRIVER"))
                .andExpect(jsonPath("$.user.institutionId").value(institutionId));
    }

    private ResultActions signIn(String email) throws Exception {
        mvc.perform(json(post("/api/v1/iam/auth/request-otp"), "{\"email\": \"" + email + "\"}"))
                .andExpect(status().isAccepted());
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(otpDelivery).send(eq(email), code.capture());
        return mvc.perform(json(post("/api/v1/iam/auth/sign-in"), """
                {"email": "%s", "otpCode": "%s"}
                """.formatted(email, code.getValue())));
    }

    private ResultActions changeDomainStatus(long actorId, long institution, long domainId, String status)
            throws Exception {
        return mvc.perform(json(patch(DOMAIN_PATH, institution, domainId), "{\"status\": \"" + status + "\"}")
                .with(as(actorId)));
    }

    private long verifiedDomain(long institution, String domain) {
        return jdbc.queryForObject("insert into iam.institution_domains (institution_id, domain, verified_at) "
                + "values (?, ?, now()) returning id", Long.class, institution, domain);
    }

    private boolean isRetired(long domainId) {
        return jdbc.queryForObject("select retired_at is not null from iam.institution_domains where id = ?",
                Boolean.class, domainId);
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

    private long institution(String name) {
        return jdbc.queryForObject("insert into iam.institutions (name) values (?) returning id", Long.class, name);
    }

    private long user(long institution, String role, String email) {
        return jdbc.queryForObject("insert into iam.users (institution_id, role, email, status) "
                + "values (?, ?, ?, 'ACTIVE') returning id", Long.class, institution, role, email);
    }
}
