package com.clauselens.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionSecretCheckTest {

    @Test
    void acceptsAStrongConfiguredSecret() {
        assertThatCode(() -> new ProductionSecretCheck(properties(
                "a-production-secret-that-is-long-enough-1234")))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsTheDevelopmentDefault() {
        assertThatThrownBy(() -> new ProductionSecretCheck(properties(
                ProductionSecretCheck.DEV_DEFAULT_SECRET)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CLAUSELENS_JWT_SECRET");
    }

    @Test
    void rejectsShortSecrets() {
        assertThatThrownBy(() -> new ProductionSecretCheck(properties("too-short")))
                .isInstanceOf(IllegalStateException.class);
    }

    private static AppProperties properties(String secret) {
        return new AppProperties(
                new AppProperties.Storage(Path.of(".")),
                new AppProperties.Security(secret, Duration.ofHours(2), false,
                        "http://localhost:3000", 8, Duration.ofMinutes(5)),
                new AppProperties.Processing(1, 1),
                new AppProperties.Limits(1024, 10, 1000, 1024, 100));
    }
}
