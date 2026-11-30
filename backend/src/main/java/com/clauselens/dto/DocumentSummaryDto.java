package com.clauselens.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Document listing entry. {@code settled} is true when the client can stop polling: the document
 * failed, completed, or reached the resting state of the last enabled pipeline stage.
 * Storage paths are deliberately absent.
 */
public record DocumentSummaryDto(
        UUID id,
        String title,
        String originalFilename,
        String contentType,
        String sourceType,
        Long fileSizeBytes,
        Integer pageCount,
        String processingStatus,
        boolean settled,
        String failureReason,
        Instant uploadedAt,
        Instant completedAt) {
}
