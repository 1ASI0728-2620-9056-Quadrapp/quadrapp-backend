package com.upc.quadrapp.notifications.infrastructure.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
public class NotificationsConfiguration {

    /** Injected only by its qualifier, so it never competes with the clock other modules inject by type. */
    @Bean(defaultCandidate = false)
    public Clock notificationsClock() {
        return Clock.systemUTC();
    }
}
