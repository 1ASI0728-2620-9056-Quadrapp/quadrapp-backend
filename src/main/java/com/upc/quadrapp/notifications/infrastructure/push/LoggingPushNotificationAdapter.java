package com.upc.quadrapp.notifications.infrastructure.push;

import com.upc.quadrapp.notifications.application.internal.outboundservices.push.PushNotificationPort;
import com.upc.quadrapp.notifications.domain.model.aggregates.DeviceToken;
import com.upc.quadrapp.notifications.domain.model.valueobjects.PushMessage;
import com.upc.quadrapp.notifications.domain.model.valueobjects.PushOutcome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Push provider used until Firebase Cloud Messaging is configured: it logs the alert instead of
 * sending it. Only the token id is logged, never the token (a device secret). A Firebase adapter
 * replaces this bean without changing the rest of the module.
 */
@Component
public class LoggingPushNotificationAdapter implements PushNotificationPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(LoggingPushNotificationAdapter.class);

    @Override
    public PushOutcome send(DeviceToken token, PushMessage message) {
        LOGGER.info("Push to token {} ({}) of user {}: {} - {} {}", token.getId(), token.getPlatform(),
                token.getUserId(), message.title(), message.body(), message.data());
        return PushOutcome.DELIVERED;
    }
}
