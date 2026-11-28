package com.upc.quadrapp.notifications.application.internal.commandservices;

import com.upc.quadrapp.notifications.application.internal.outboundservices.acl.ParkingLotDirectoryPort;
import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.AlertDeliveryPersistencePort;
import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.AlertSubscriptionPersistencePort;
import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.DeviceTokenPersistencePort;
import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.NotificationPreferencesPersistencePort;
import com.upc.quadrapp.notifications.application.internal.outboundservices.push.PushNotificationPort;
import com.upc.quadrapp.notifications.domain.model.aggregates.AlertSubscription;
import com.upc.quadrapp.notifications.domain.model.aggregates.NotificationPreferences;
import com.upc.quadrapp.notifications.domain.model.valueobjects.AlertType;
import com.upc.quadrapp.notifications.domain.model.valueobjects.NotificationLocale;
import com.upc.quadrapp.notifications.domain.model.valueobjects.PushMessage;
import com.upc.quadrapp.notifications.domain.model.valueobjects.PushOutcome;
import com.upc.quadrapp.notifications.domain.services.AlertDispatchService;
import com.upc.quadrapp.notifications.domain.services.AlertMessageComposer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Sends the alerts. For every candidate user it checks the preferences (a user with alerts off
 * keeps the subscriptions and gets nothing, US23 scenario 3), records the condition once
 * (repeated alerts are never sent, scenario 4) and pushes the text to each valid device token,
 * invalidating the ones the provider rejects (TS12, scenario 3).
 */
@Service
public class AlertDispatchServiceImpl implements AlertDispatchService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AlertDispatchServiceImpl.class);
    private static final long LOW_ARRIVAL_WINDOW_MINUTES = 15;

    private final AlertSubscriptionPersistencePort subscriptions;
    private final NotificationPreferencesPersistencePort preferences;
    private final DeviceTokenPersistencePort tokens;
    private final AlertDeliveryPersistencePort deliveries;
    private final PushNotificationPort push;
    private final ParkingLotDirectoryPort parkingLots;
    private final AlertMessageComposer composer = new AlertMessageComposer();
    private final Clock clock;
    private final ZoneId timeZone;

    public AlertDispatchServiceImpl(
            AlertSubscriptionPersistencePort subscriptions,
            NotificationPreferencesPersistencePort preferences,
            DeviceTokenPersistencePort tokens,
            AlertDeliveryPersistencePort deliveries,
            PushNotificationPort push,
            ParkingLotDirectoryPort parkingLots,
            @Qualifier("notificationsClock") Clock clock,
            @Value("${quadrapp.notifications.time-zone:${quadrapp.prediction.time-zone:America/Lima}}") ZoneId timeZone
    ) {
        this.subscriptions = subscriptions;
        this.preferences = preferences;
        this.tokens = tokens;
        this.deliveries = deliveries;
        this.push = push;
        this.parkingLots = parkingLots;
        this.clock = clock;
        this.timeZone = timeZone;
    }

    @Override
    @Transactional
    public int onSaturationForecasted(Long institutionId, Long parkingLotId, Instant saturationExpectedAt,
                                      BigDecimal expectedOccupancyPct) {
        LocalDateTime expectedAt = LocalDateTime.ofInstant(saturationExpectedAt, timeZone);
        String lotName = lotName(parkingLotId);
        int sent = 0;
        for (AlertSubscription subscription : subscriptions.findActiveByParkingLotId(parkingLotId)) {
            if (!subscription.getSlot().covers(expectedAt)) {
                continue;
            }
            // One alert per subscription and day: the same forecast repeats every 5 minutes.
            String condition = "SATURATION:" + subscription.getId() + ":" + expectedAt.toLocalDate();
            sent += alert(subscription.getUserId(), parkingLotId, AlertType.SATURATION, condition,
                    locale -> composer.saturation(locale, parkingLotId, lotName, expectedAt, expectedOccupancyPct));
        }
        return sent;
    }

    @Override
    @Transactional
    public int onLowArrivalAdvice(Long userId, Long parkingLotId, int etaMinutes, BigDecimal probabilityOfSpace,
                                  Instant generatedAt) {
        // Asking again for the same quarter of an hour does not repeat the alert.
        long window = generatedAt.getEpochSecond() / (LOW_ARRIVAL_WINDOW_MINUTES * 60);
        String condition = "LOW_ARRIVAL:" + parkingLotId + ":" + window;
        String lotName = lotName(parkingLotId);
        return alert(userId, parkingLotId, AlertType.LOW_ARRIVAL, condition,
                locale -> composer.lowArrival(locale, parkingLotId, lotName, etaMinutes, probabilityOfSpace));
    }

    @Override
    @Transactional
    public int onCampusEvent(Long campusEventId, Long institutionId, Long parkingLotId, Instant startAt,
                             Instant endAt, String impact) {
        if (!endAt.isAfter(clock.instant())) {
            return 0;
        }
        LocalDateTime start = LocalDateTime.ofInstant(startAt, timeZone);
        LocalDateTime end = LocalDateTime.ofInstant(endAt, timeZone);
        List<AlertSubscription> candidates = parkingLotId != null
                ? subscriptions.findActiveByParkingLotId(parkingLotId)
                : subscriptions.findActiveByInstitutionId(institutionId);
        Set<String> alerted = new LinkedHashSet<>();
        int sent = 0;
        for (AlertSubscription subscription : candidates) {
            if (!subscription.getInstitutionId().equals(institutionId)
                    || !subscription.getSlot().overlaps(start, end)
                    || !alerted.add(subscription.getUserId() + ":" + subscription.getParkingLotId())) {
                continue;
            }
            Long lotId = subscription.getParkingLotId();
            String lotName = lotName(lotId);
            String condition = "CAMPUS_EVENT:" + campusEventId + ":" + lotId;
            sent += alert(subscription.getUserId(), lotId, AlertType.CAMPUS_EVENT, condition,
                    locale -> composer.campusEvent(locale, lotId, lotName, start, impact));
        }
        return sent;
    }

    /** 30 days of delivery log are enough to stop any repeated alert. */
    @Override
    @Transactional
    public int purgeOldDeliveries() {
        return deliveries.deleteSentBefore(clock.instant().minus(30, ChronoUnit.DAYS));
    }

    private int alert(Long userId, Long parkingLotId, AlertType type, String condition,
                      Function<NotificationLocale, PushMessage> message) {
        NotificationPreferences userPreferences = preferences.findByUserId(userId)
                .orElseGet(() -> NotificationPreferences.defaults(userId, NotificationLocale.ES_419));
        if (!userPreferences.allows(type)) {
            return 0;
        }
        if (!deliveries.recordIfNew(userId, parkingLotId, type, condition, clock.instant())) {
            return 0;
        }
        PushMessage text = message.apply(userPreferences.locale());
        int delivered = 0;
        for (var token : tokens.findValidByUserId(userId)) {
            PushOutcome outcome = push.send(token, text);
            if (outcome == PushOutcome.DELIVERED) {
                delivered++;
            } else if (outcome == PushOutcome.INVALID_TOKEN) {
                token.invalidate(clock.instant());
                tokens.save(token);
                LOGGER.info("Push token {} of user {} was rejected by the provider and invalidated.",
                        token.getId(), userId);
            }
        }
        return delivered;
    }

    private String lotName(Long parkingLotId) {
        return parkingLots.nameOf(parkingLotId).orElse("#" + parkingLotId);
    }
}
