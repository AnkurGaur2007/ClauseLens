package com.clauselens;

import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the primary integration-test database path. Skipped automatically when no Docker daemon
 * is available; {@link com.clauselens.support.TestDatabase} then falls back to H2 in PostgreSQL
 * mode (see docs/DECISIONS.md, D-04).
 */
@Testcontainers(disabledWithoutDocker = true)
class TestcontainersPostgresTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @Test
    void startsPostgres17() throws Exception {
        assertThat(POSTGRES.isRunning()).isTrue();
        try (Connection connection = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("select current_setting('server_version_num')::int / 10000")) {
            assertThat(result.next()).isTrue();
            assertThat(result.getInt(1)).isEqualTo(17);
        }
    }
}
