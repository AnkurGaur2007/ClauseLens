package com.clauselens.support;

import com.clauselens.config.AppProperties;

import java.nio.file.Path;
import java.time.Duration;

public final class TestProperties {

    private TestProperties() {
    }

    public static AppProperties defaults(Path storageRoot) {
        return build(storageRoot, 10L * 1024 * 1024, 300, 50L * 1024 * 1024, 100);
    }

    public static AppProperties build(Path storageRoot, long maxFileBytes, int maxPdfPages,
                                      long docxMaxUncompressed, int docxRatio) {
        return new AppProperties(
                new AppProperties.Storage(storageRoot),
                new AppProperties.Security(
                        "test-secret-value-that-is-long-enough-123456",
                        Duration.ofHours(2),
                        false,
                        "http://localhost:3000",
                        8,
                        Duration.ofMinutes(5)),
                new AppProperties.Processing(2, 10),
                new AppProperties.Limits(
                        maxFileBytes,
                        maxPdfPages,
                        200_000,
                        docxMaxUncompressed,
                        docxRatio));
    }
}
