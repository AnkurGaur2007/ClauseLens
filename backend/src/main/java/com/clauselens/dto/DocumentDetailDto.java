package com.clauselens.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Full document metadata. Extracted text and the page map are served separately by
 * {@code GET /api/documents/{id}/text} so listing and polling stay cheap.
 */
public record DocumentDetailDto(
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
        Instant completedAt,
        ExtractionInfoDto extraction) {
}
