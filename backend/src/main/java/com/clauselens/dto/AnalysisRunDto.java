package com.clauselens.dto;

import java.time.Instant;
import java.util.UUID;

public record AnalysisRunDto(
        UUID id,
        UUID documentId,
        String configVersion,
        String methodName,
        String nlpBackend,
        Instant startedAt,
        Instant finishedAt,
        Integer processingMs,
        String status,
        String errorMessage) {
}
