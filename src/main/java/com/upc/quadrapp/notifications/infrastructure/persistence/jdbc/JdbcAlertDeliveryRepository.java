package com.upc.quadrapp.notifications.infrastructure.persistence.jdbc;

import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.AlertDeliveryPersistencePort;
import com.upc.quadrapp.notifications.domain.model.valueobjects.AlertType;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.ZoneOffset;

/** The unique key makes the check atomic, also between replicas handling the same event. */
@Repository
public class JdbcAlertDeliveryRepository implements AlertDeliveryPersistencePort {

    private static final String INSERT_IF_NEW = """
            INSERT INTO notifications.alert_deliveries (user_id, parking_lot_id, alert_type, condition_key, sent_at)
            VALUES (:user, :lot, :type, :condition, :sentAt)
            ON CONFLICT (user_id, condition_key) DO NOTHING
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcAlertDeliveryRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean recordIfNew(Long userId, Long parkingLotId, AlertType type, String conditionKey, Instant sentAt) {
        var params = new MapSqlParameterSource()
                .addValue("user", userId)
                .addValue("lot", parkingLotId)
                .addValue("type", type.name())
                .addValue("condition", conditionKey)
                .addValue("sentAt", sentAt.atOffset(ZoneOffset.UTC));
        return jdbc.update(INSERT_IF_NEW, params) == 1;
    }

    @Override
    public int deleteSentBefore(Instant cutoff) {
        return jdbc.update("DELETE FROM notifications.alert_deliveries WHERE sent_at < :cutoff",
                new MapSqlParameterSource("cutoff", cutoff.atOffset(ZoneOffset.UTC)));
    }
}
