package com.clauselens.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.nio.charset.StandardCharsets;

/**
 * The dev default secret is committed, so it must never protect a production deployment. Spring
 * fails the context (search-aborts startup) if the {@code prod} profile uses it or a short secret.
 */
@Configuration
@Profile("prod")
public class ProductionSecretCheck {

    static final String DEV_DEFAULT_SECRET =
            "clauselens-local-development-secret-change-me-please";

    public ProductionSecretCheck(AppProperties properties) {
        String secret = properties.security().jwtSecret();
        if (secret == null
                || DEV_DEFAULT_SECRET.equals(secret)
                || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "CLAUSELENS_JWT_SECRET must be changed and at least 32 bytes long in the prod profile.");
        }
    }
}
