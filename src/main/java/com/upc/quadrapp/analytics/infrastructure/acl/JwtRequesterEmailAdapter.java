package com.upc.quadrapp.analytics.infrastructure.acl;

import com.upc.quadrapp.analytics.application.internal.outboundservices.acl.RequesterEmailPort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Reads the email address from the {@code email} claim of the access token IAM signed for the
 * session, so Analytics needs neither the IAM tables nor a new IAM call to address the report.
 */
@Component
public class JwtRequesterEmailAdapter implements RequesterEmailPort {

    static final String EMAIL_CLAIM = "email";

    @Override
    public String currentUserEmail() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwt) {
            String email = jwt.getToken().getClaimAsString(EMAIL_CLAIM);
            if (email != null && !email.isBlank()) {
                return email;
            }
        }
        throw new AccessDeniedException("The session has no email address to send the report to.");
    }
}
