package com.upc.quadrapp.notifications.infrastructure.persistence.jdbc;

import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.NotificationRulePersistencePort;
import com.upc.quadrapp.notifications.domain.model.aggregates.NotificationRule;
import com.upc.quadrapp.notifications.domain.model.valueobjects.StaffAlertType;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

/** Rules are replaced as a set: deleting first keeps the one-rule-per-type key free for the new rows. */
@Repository
public class JdbcNotificationRuleRepository implements NotificationRulePersistencePort {

    private static final String INSERT = """
            INSERT INTO notifications.notification_rules
                (parking_lot_id, institution_id, alert_type, enabled, min_interval_minutes, updated_at)
            VALUES (:lot, :institution, :type, :enabled, :interval, now())
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcNotificationRuleRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<NotificationRule> findByParkingLotId(Long parkingLotId) {
        return jdbc.query("""
                        SELECT parking_lot_id, institution_id, alert_type, enabled, min_interval_minutes
                        FROM notifications.notification_rules
                        WHERE parking_lot_id = :lot
                        ORDER BY alert_type
                        """,
                new MapSqlParameterSource("lot", parkingLotId),
                (rs, row) -> new NotificationRule(
                        rs.getLong("parking_lot_id"),
                        rs.getLong("institution_id"),
                        StaffAlertType.valueOf(rs.getString("alert_type")),
                        rs.getBoolean("enabled"),
                        rs.getInt("min_interval_minutes")
                ));
    }

    @Override
    public void replace(Long parkingLotId, List<NotificationRule> rules) {
        jdbc.update("DELETE FROM notifications.notification_rules WHERE parking_lot_id = :lot",
                new MapSqlParameterSource("lot", parkingLotId));
        if (rules.isEmpty()) {
            return;
        }
        jdbc.batchUpdate(INSERT, rules.stream()
                .map(rule -> new MapSqlParameterSource()
                        .addValue("lot", rule.parkingLotId())
                        .addValue("institution", rule.institutionId())
                        .addValue("type", rule.alertType().name())
                        .addValue("enabled", rule.enabled())
                        .addValue("interval", rule.minIntervalMinutes()))
                .toArray(MapSqlParameterSource[]::new));
    }
}
