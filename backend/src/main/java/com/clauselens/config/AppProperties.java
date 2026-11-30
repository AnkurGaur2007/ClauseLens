package com.clauselens.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;
import java.time.Duration;

/**
 * Application settings, all bound from environment variables documented in .env.example.
 * Secrets are never logged.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Storage storage,
        Security security,
        Processing processing,
        Limits limits) {

    public record Storage(Path root) {
    }

    public record Security(
            String jwtSecret,
            Duration jwtTtl,
            boolean cookieSecure,
            String corsAllowedOrigin,
            int loginMaxAttempts,
            Duration loginWindow) {
    }

    public record Processing(int workerThreads, int queueCapacity) {
    }

    public record Limits(
            long maxFileSizeBytes,
            int maxPdfPages,
            int maxPastedTextChars,
            long docxMaxUncompressedBytes,
            int docxMaxCompressionRatio) {
    }
}
