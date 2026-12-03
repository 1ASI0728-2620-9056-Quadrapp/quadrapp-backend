package com.upc.quadrapp.iam.infrastructure.mail.log.services;

import com.upc.quadrapp.iam.application.internal.outboundservices.mail.InvitationDeliveryService;
import com.upc.quadrapp.iam.application.internal.outboundservices.mail.OtpDeliveryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Local development without a mail server: with {@code quadrapp.mail.delivery=log} the access codes
 * and invitations are written to the log instead of being sent. It only exists in the {@code dev}
 * profile, because a log with access codes lets anyone who reads it sign in.
 */
@Configuration(proxyBeanMethods = false)
@Profile("dev")
@ConditionalOnProperty(name = "quadrapp.mail.delivery", havingValue = "log")
public class LogMailConfiguration {

    private static final Logger LOGGER = LoggerFactory.getLogger(LogMailConfiguration.class);

    @Bean
    OtpDeliveryService logOtpDeliveryService() {
        return (email, code) -> LOGGER.info("[DEV MAIL] access code for {}: {}", email, code);
    }

    @Bean
    InvitationDeliveryService logInvitationDeliveryService() {
        return (email, token) -> LOGGER.info("[DEV MAIL] invitation token for {}: {}", email, token);
    }
}
