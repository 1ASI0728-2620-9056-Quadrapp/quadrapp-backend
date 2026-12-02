package com.upc.quadrapp.notifications.application.internal.outboundservices.push;

import com.upc.quadrapp.notifications.domain.model.aggregates.DeviceToken;
import com.upc.quadrapp.notifications.domain.model.valueobjects.PushMessage;
import com.upc.quadrapp.notifications.domain.model.valueobjects.PushOutcome;

/** Messaging provider (Firebase Cloud Messaging in production) behind an anticorruption port. */
public interface PushNotificationPort {

    PushOutcome send(DeviceToken token, PushMessage message);
}
