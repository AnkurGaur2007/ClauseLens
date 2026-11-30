package com.clauselens.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record DashboardDto(
        long documentCount,
        long clauseCount,
        long analysedClauseCount,
        Double averageComplexityScore,
        long highComplexityCount,
        Map<String, Integer> categoryDistribution,
        List<RecentDocument> recentDocuments) {

    public record RecentDocument(UUID id, String title, String processingStatus, Instant uploadedAt,
                                 Double complexityScore) {
    }
}
