package com.upc.quadrapp.analytics.infrastructure.mail.log.services;

import com.upc.quadrapp.analytics.application.internal.outboundservices.mail.ReportDeliveryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Local development without a mail server: with {@code quadrapp.mail.delivery=log} the reports
 * are written to the log instead of being sent, like the IAM emails ({@code dev} profile only).
 */
@Configuration(proxyBeanMethods = false)
@Profile("dev")
@ConditionalOnProperty(name = "quadrapp.mail.delivery", havingValue = "log")
public class LogReportMailConfiguration {

    private static final Logger LOGGER = LoggerFactory.getLogger(LogReportMailConfiguration.class);

    @Bean
    ReportDeliveryService logReportDeliveryService() {
        return (email, fileName, csv) -> LOGGER.info("[DEV MAIL] analytics report {} for {}:\n{}",
                fileName, email, csv);
    }
}
