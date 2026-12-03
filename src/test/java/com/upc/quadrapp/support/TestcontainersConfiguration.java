package com.upc.quadrapp.support;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Gives each test context a real and empty PostgreSQL as the application data source: a Docker
 * container by default, or a new database on an existing server when {@code QUADRAPP_TEST_DB_URL}
 * is set (for example {@code jdbc:postgresql://localhost:5432/}), so the tests also run without
 * Docker. The user needs the CREATEDB privilege.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    static final String POSTGRES_IMAGE = "postgres:16-alpine";

    @Bean
    @ServiceConnection
    @ConditionalOnExpression("'${quadrapp.test.db-url:}'.isEmpty()")
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(POSTGRES_IMAGE);
    }

    @Bean
    @ConditionalOnExpression("!'${quadrapp.test.db-url:}'.isEmpty()")
    static DynamicPropertyRegistrar localDatabase(Environment environment) {
        String server = environment.getRequiredProperty("quadrapp.test.db-url");
        String user = environment.getProperty("quadrapp.test.db-username", "postgres");
        String password = environment.getProperty("quadrapp.test.db-password", "");
        String database = "quadrapp_test_" + UUID.randomUUID().toString().replace("-", "");
        try (var connection = DriverManager.getConnection(server + "postgres", user, password);
             var statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + database);
        } catch (SQLException failure) {
            throw new IllegalStateException("Could not create a test database on " + server, failure);
        }
        dropOnExit(server, user, password, database);
        return registry -> {
            registry.add("spring.datasource.url", () -> server + database);
            registry.add("spring.datasource.username", () -> user);
            registry.add("spring.datasource.password", () -> password);
        };
    }

    private static void dropOnExit(String server, String user, String password, String database) {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try (var connection = DriverManager.getConnection(server + "postgres", user, password);
                 var statement = connection.createStatement()) {
                statement.execute("DROP DATABASE IF EXISTS " + database + " WITH (FORCE)");
            } catch (SQLException ignored) {
                // Best effort: a leftover quadrapp_test_* database is harmless.
            }
        }));
    }
}
