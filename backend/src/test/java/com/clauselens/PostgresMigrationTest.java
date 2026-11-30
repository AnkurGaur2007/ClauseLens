package com.clauselens;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the production Flyway migrations against PostgreSQL 17. This is the primary database path;
 * it is skipped when no Docker daemon is available (see docs/DECISIONS.md for the H2 fallback).
 */
@Testcontainers(disabledWithoutDocker = true)
class PostgresMigrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @Test
    void migrationsApplyAndSeedReferenceData() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .load();

        flyway.migrate();

        assertThat(flyway.info().applied()).hasSize(5);
        try (Connection connection = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             Statement statement = connection.createStatement()) {

            List<String> tables = new ArrayList<>();
            try (ResultSet result = statement.executeQuery(
                    "select table_name from information_schema.tables where table_schema = 'public'")) {
                while (result.next()) {
                    tables.add(result.getString(1));
                }
            }
            assertThat(tables).contains(
                    "app_user", "document", "document_text", "document_page", "clause",
                    "analysis_run", "clause_analysis", "detected_term", "clause_explanation",
                    "clause_human_rating", "legal_term");

            try (ResultSet result = statement.executeQuery("select count(*) from legal_term")) {
                assertThat(result.next()).isTrue();
                assertThat(result.getInt(1)).isGreaterThanOrEqualTo(60);
            }

            try (ResultSet result = statement.executeQuery(
                    "select count(*) from information_schema.columns where table_name = 'clause' "
                            + "and column_name in ('clause_type', 'depth', 'flags')")) {
                assertThat(result.next()).isTrue();
                assertThat(result.getInt(1)).isEqualTo(3);
            }

            // The status CHECK constraint is enforced by the database.
            try (ResultSet result = statement.executeQuery(
                    "select count(*) from information_schema.check_constraints "
                            + "where constraint_name = 'document_status_check'")) {
                assertThat(result.next()).isTrue();
                assertThat(result.getInt(1)).isEqualTo(1);
            }

            try (ResultSet result = statement.executeQuery(
                    "select count(*) from information_schema.columns where table_name = 'app_user' "
                            + "and column_name = 'role'")) {
                assertThat(result.next()).isTrue();
                assertThat(result.getInt(1)).isEqualTo(1);
            }

            try (ResultSet result = statement.executeQuery(
                    "select count(*) from information_schema.columns where table_name = 'clause_analysis' "
                            + "and column_name in ('score_unavailable_reason', 'low_confidence')")) {
                assertThat(result.next()).isTrue();
                assertThat(result.getInt(1)).isEqualTo(2);
            }

            try (ResultSet result = statement.executeQuery(
                    "select count(*) from information_schema.columns where table_name = 'analysis_run' "
                            + "and column_name in ('error_message', 'nlp_backend')")) {
                assertThat(result.next()).isTrue();
                assertThat(result.getInt(1)).isEqualTo(2);
            }
        }
    }
}
