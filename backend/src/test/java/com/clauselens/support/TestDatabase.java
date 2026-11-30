package com.clauselens.support;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Provides the database for integration tests.
 *
 * <p>Primary path: Testcontainers with {@code postgres:17-alpine}. This runs the real Flyway
 * migrations, including PostgreSQL-specific types and constraints.
 *
 * <p>Fallback (no Docker daemon reachable): H2 in PostgreSQL compatibility mode with a
 * Hibernate-generated schema for the entities used in this prompt. This keeps the API, auth,
 * upload, and ownership tests running on machines where Docker is unavailable, at the cost of not
 * exercising the PostgreSQL-specific migrations locally. {@code PostgresMigrationTest} runs those
 * migrations whenever Docker is available, and {@code docker compose up} exercises them in the
 * documented deployment path.
 *
 * <p>Force a path with {@code CLAUSELENS_TEST_DB=testcontainers} or {@code CLAUSELENS_TEST_DB=h2}.
 */
public final class TestDatabase {

    private static final Logger log = LoggerFactory.getLogger(TestDatabase.class);
    private static final Object LOCK = new Object();

    public record DatabaseConfig(
            String jdbcUrl,
            String username,
            String password,
            String driverClassName,
            boolean postgres) {
    }

    private static DatabaseConfig config;
    private static PostgreSQLContainer<?> container;

    private TestDatabase() {
    }

    public static DatabaseConfig config() {
        synchronized (LOCK) {
            if (config == null) {
                config = start();
            }
            return config;
        }
    }

    private static DatabaseConfig start() {
        if (shouldTryDocker()) {
            try {
                container = new PostgreSQLContainer<>(DockerImageName.parse("postgres:17-alpine"));
                container.start();
                log.info("Integration tests use Testcontainers PostgreSQL on port {}",
                        container.getMappedPort(5432));
                Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                    try {
                        container.stop();
                    } catch (Exception ignored) {
                        // JVM is shutting down.
                    }
                }, "test-db-shutdown"));
                return new DatabaseConfig(container.getJdbcUrl(), container.getUsername(),
                        container.getPassword(), "org.postgresql.Driver", true);
            } catch (RuntimeException ex) {
                log.info("Testcontainers PostgreSQL is unavailable ({}); using H2 fallback.",
                        ex.getClass().getSimpleName());
            }
        }
        log.info("Integration tests use H2 in PostgreSQL compatibility mode.");
        return new DatabaseConfig(
                "jdbc:h2:mem:clauselens;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
                "sa", "", "org.h2.Driver", false);
    }

    private static boolean shouldTryDocker() {
        String mode = System.getenv("CLAUSELENS_TEST_DB");
        if ("h2".equalsIgnoreCase(mode)) {
            return false;
        }
        if ("testcontainers".equalsIgnoreCase(mode)) {
            return true;
        }
        try {
            return DockerClientFactory.instance().isDockerAvailable();
        } catch (Throwable ex) {
            return false;
        }
    }
}
