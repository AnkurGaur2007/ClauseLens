package com.clauselens.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class AbstractIntegrationTest {

    protected static final Path STORAGE_ROOT = createStorageRoot();

    @LocalServerPort
    protected int port;

    @DynamicPropertySource
    static void applicationProperties(DynamicPropertyRegistry registry) {
        TestDatabase.DatabaseConfig database = TestDatabase.config();
        registry.add("spring.datasource.url", database::jdbcUrl);
        registry.add("spring.datasource.username", database::username);
        registry.add("spring.datasource.password", database::password);
        registry.add("spring.datasource.driver-class-name", database::driverClassName);
        // Flyway migrations are PostgreSQL-specific; the H2 fallback uses a generated schema.
        registry.add("spring.flyway.enabled", database::postgres);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> database.postgres() ? "none" : "create-drop");
        registry.add("app.storage.root", STORAGE_ROOT::toString);
        registry.add("app.security.jwt-secret",
                () -> "integration-test-secret-that-is-definitely-long-enough");
        registry.add("app.security.cors-allowed-origin", () -> "http://localhost:3000");
        registry.add("app.processing.worker-threads", () -> "2");
        registry.add("app.processing.queue-capacity", () -> "20");
        registry.add("app.limits.max-pdf-pages", () -> "20");
    }

    protected ApiTestClient newClient() {
        return new ApiTestClient(port);
    }

    protected static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@example.com";
    }

    protected static Path filesDirectory() {
        return STORAGE_ROOT.resolve("files");
    }

    private static Path createStorageRoot() {
        try {
            return Files.createTempDirectory("clauselens-test-storage-");
        } catch (IOException ex) {
            throw new IllegalStateException("Could not create test storage directory", ex);
        }
    }
}
