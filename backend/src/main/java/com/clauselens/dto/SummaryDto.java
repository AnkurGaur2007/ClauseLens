package com.clauselens.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record SummaryDto(
        UUID documentId,
        UUID latestRunId,
        String configVersion,
        String methodName,
        String nlpBackend,
        Instant analyzedAt,
        int clauseCount,
        int scoredClauseCount,
        Double overallComplexity,
        String overallCategory,
        Map<String, Integer> distribution,
        List<TopClause> topClauses) {

    public record TopClause(UUID clauseId, String clauseNumber, String heading, Double score,
                            String category, String excerpt) {
    }
}
