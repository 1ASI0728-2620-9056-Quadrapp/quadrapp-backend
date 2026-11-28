package com.upc.quadrapp.notifications.application.internal.commandservices;

import com.upc.quadrapp.notifications.application.internal.outboundservices.acl.ParkingLotDirectoryPort;
import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.AlertDeliveryPersistencePort;
import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.AlertSubscriptionPersistencePort;
import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.DeviceTokenPersistencePort;
import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.NotificationPreferencesPersistencePort;
import com.upc.quadrapp.notifications.application.internal.outboundservices.push.PushNotificationPort;
import com.upc.quadrapp.notifications.domain.model.aggregates.AlertSubscription;
import com.upc.quadrapp.notifications.domain.model.aggregates.DeviceToken;
import com.upc.quadrapp.notifications.domain.model.aggregates.NotificationPreferences;
import com.upc.quadrapp.notifications.domain.model.valueobjects.AlertType;
import com.upc.quadrapp.notifications.domain.model.valueobjects.DevicePlatform;
import com.upc.quadrapp.notifications.domain.model.valueobjects.NotificationLocale;
import com.upc.quadrapp.notifications.domain.model.valueobjects.PushMessage;
import com.upc.quadrapp.notifications.domain.model.valueobjects.PushOutcome;
import com.upc.quadrapp.notifications.domain.model.valueobjects.WeeklyTimeSlot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class AlertDispatchServiceImplTest {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private static final Instant NOW = Instant.parse("2026-11-23T12:00:00Z"); // Monday 07:00 in Lima
    private static final Long LOT = 4L;
    private static final Long INSTITUTION = 1L;
    private static final Long DRIVER = 10L;

    private final List<AlertSubscription> subscriptions = new ArrayList<>();
    private final Map<Long, NotificationPreferences> preferences = new HashMap<>();
    private final Map<String, DeviceToken> tokens = new HashMap<>();
    private final Set<String> deliveries = new HashSet<>();
    private final List<PushMessage> pushed = new ArrayList<>();
    private PushOutcome providerAnswer = PushOutcome.DELIVERED;

    private AlertDispatchServiceImpl dispatch;

    @BeforeEach
    void setUp() {
        dispatch = new AlertDispatchServiceImpl(
                subscriptionStore(), preferenceStore(), tokenStore(), deliveryLog(),
                (token, message) -> {
                    pushed.add(message);
                    return providerAnswer;
                },
                new ParkingLotDirectoryPort() {
                    @Override
                    public Optional<Long> readableParkingLotInstitution(Long parkingLotId) {
                        return Optional.of(INSTITUTION);
                    }

                    @Override
                    public Optional<String> nameOf(Long parkingLotId) {
                        return Optional.of("Monterrico");
                    }
                },
                Clock.fixed(NOW, ZoneOffset.UTC),
                LIMA);
        // Mondays 07:00-09:00 at lot 4.
        subscriptions.add(new AlertSubscription(1L, DRIVER, INSTITUTION, LOT,
                new WeeklyTimeSlot(Set.of(DayOfWeek.MONDAY), LocalTime.of(7, 0), LocalTime.of(9, 0)),
                true, NOW, NOW));
        tokens.put("token-a", new DeviceToken(1L, "token-a", DRIVER, DevicePlatform.ANDROID, true, NOW, null));
    }

    @Test
    void alertsASaturationInsideTheSubscribedSlotOnlyOncePerDay() {
        Instant saturationAt = Instant.parse("2026-11-23T13:30:00Z"); // Monday 08:30 in Lima

        int first = dispatch.onSaturationForecasted(INSTITUTION, LOT, saturationAt, new BigDecimal("93.4"));
        int repeated = dispatch.onSaturationForecasted(INSTITUTION, LOT, saturationAt.plusSeconds(300), new BigDecimal("95"));

        assertThat(first).isEqualTo(1);
        assertThat(repeated).isZero();
        assertThat(pushed).hasSize(1);
        assertThat(pushed.getFirst().title()).isEqualTo("Estacionamiento casi lleno");
        assertThat(pushed.getFirst().body()).contains("Monterrico", "08:30", "93");
        assertThat(pushed.getFirst().data()).containsEntry("type", "SATURATION").containsEntry("lotId", "4");
    }

    @Test
    void ignoresASaturationOutsideTheSlot() {
        int sent = dispatch.onSaturationForecasted(INSTITUTION, LOT, Instant.parse("2026-11-23T15:00:00Z"), BigDecimal.TEN);

        assertThat(sent).isZero();
        assertThat(pushed).isEmpty();
    }

    @Test
    void keepsTheSubscriptionButSendsNothingWhenAlertsAreOff() {
        preferences.put(DRIVER, new NotificationPreferences(DRIVER, false, true, true, true, true, NotificationLocale.ES_419));

        int sent = dispatch.onSaturationForecasted(INSTITUTION, LOT, Instant.parse("2026-11-23T13:30:00Z"), BigDecimal.TEN);

        assertThat(sent).isZero();
        assertThat(pushed).isEmpty();
        assertThat(subscriptions).hasSize(1);
    }

    @Test
    void invalidatesATokenTheProviderRejects() {
        providerAnswer = PushOutcome.INVALID_TOKEN;

        dispatch.onLowArrivalAdvice(DRIVER, LOT, 20, new BigDecimal("0.150"), NOW);

        assertThat(tokens.get("token-a").isValid()).isFalse();
        assertThat(pushed.getFirst().body()).contains("20 min", "15 %");
    }

    @Test
    void alertsCampusEventsOnlyToUsersWhoEnabledThem() {
        Instant start = Instant.parse("2026-11-30T12:30:00Z"); // next Monday 07:30 in Lima
        Instant end = start.plusSeconds(3 * 3600);

        assertThat(dispatch.onCampusEvent(5L, INSTITUTION, LOT, start, end, "HIGH")).isZero();

        preferences.put(DRIVER, new NotificationPreferences(DRIVER, true, true, true, true, true, NotificationLocale.EN_US));
        assertThat(dispatch.onCampusEvent(6L, INSTITUTION, LOT, start, end, "HIGH")).isEqualTo(1);
        assertThat(pushed.getFirst().title()).isEqualTo("Campus event");
    }

    private AlertSubscriptionPersistencePort subscriptionStore() {
        return new AlertSubscriptionPersistencePort() {
            public AlertSubscription save(AlertSubscription subscription) { return subscription; }
            public Optional<AlertSubscription> findByIdAndUserId(Long id, Long userId) { return Optional.empty(); }
            public List<AlertSubscription> findByUserId(Long userId) { return subscriptions; }
            public List<AlertSubscription> findActiveByParkingLotId(Long parkingLotId) {
                return subscriptions.stream().filter(s -> s.isActive() && s.getParkingLotId().equals(parkingLotId)).toList();
            }
            public List<AlertSubscription> findActiveByInstitutionId(Long institutionId) {
                return subscriptions.stream().filter(AlertSubscription::isActive).toList();
            }
            public void delete(Long id) { subscriptions.removeIf(s -> s.getId().equals(id)); }
        };
    }

    private NotificationPreferencesPersistencePort preferenceStore() {
        return new NotificationPreferencesPersistencePort() {
            public Optional<NotificationPreferences> findByUserId(Long userId) { return Optional.ofNullable(preferences.get(userId)); }
            public NotificationPreferences save(NotificationPreferences value) { preferences.put(value.userId(), value); return value; }
        };
    }

    private DeviceTokenPersistencePort tokenStore() {
        return new DeviceTokenPersistencePort() {
            public Optional<DeviceToken> findByToken(String token) { return Optional.ofNullable(tokens.get(token)); }
            public List<DeviceToken> findValidByUserId(Long userId) {
                return tokens.values().stream().filter(t -> t.isValid() && t.getUserId().equals(userId)).toList();
            }
            public DeviceToken save(DeviceToken token) { tokens.put(token.getToken(), token); return token; }
            public void deleteByToken(String token) { tokens.remove(token); }
        };
    }

    private AlertDeliveryPersistencePort deliveryLog() {
        return new AlertDeliveryPersistencePort() {
            public boolean recordIfNew(Long userId, Long parkingLotId, AlertType type, String conditionKey, Instant sentAt) {
                return deliveries.add(userId + ":" + conditionKey);
            }
            public int deleteSentBefore(Instant cutoff) { return 0; }
        };
    }
}
