package com.upc.quadrapp.notifications.infrastructure.persistence.flyway;

import com.upc.quadrapp.shared.infrastructure.persistence.flyway.ModuleSchemaMigrations;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationInitializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.util.List;

/** Migrates the {@code notifications} schema owned by the Notifications bounded context. */
@Configuration(proxyBeanMethods = false)
public class NotificationsSchemaMigrationConfiguration {

    public static final String SCHEMA = "notifications";

    /** Tables created by this module's migrations. */
    public static final List<String> TABLES = List.of(
            "alert_subscriptions", "notification_preferences", "device_tokens", "alert_deliveries");

    @Bean
    public FlywayMigrationInitializer notificationsSchemaMigration(DataSource dataSource) {
        return ModuleSchemaMigrations.forSchema(dataSource, SCHEMA, TABLES);
    }
}
