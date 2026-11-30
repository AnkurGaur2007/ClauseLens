package com.clauselens.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record AnalysisDto(
        UUID id,
        UUID clauseId,
        UUID analysisRunId,
        Double complexityScore,
        String complexityCategory,
        String scoreUnavailableReason,
        boolean lowConfidence,
        int sentenceCount,
        int wordCount,
        double avgSentenceLength,
        int difficultWordCount,
        int legalTermCount,
        Double fleschReadingEase,
        Double fleschKincaidGrade,
        Map<String, Object> indicatorScores,
        Map<String, Object> features,
        List<Map<String, Object>> warnings,
        List<Map<String, Object>> scoreBreakdown,
        String configVersion,
        Integer processingMs,
        List<DetectedTermDto> detectedTerms,
        ExplanationDto explanation,
        Instant createdAt) {

    public record DetectedTermDto(UUID id, String term, String category, String definition,
                                  int startOffset, int endOffset) {
    }

    public record ExplanationDto(UUID id, String whyHard, String simplifiedText,
                                 List<ExplanationResultDto> keyTerms, boolean preservationPassed,
                                 List<String> preservationReasons, String generatedBy,
                                 String disclaimer, Instant createdAt) {
    }

    public record ExplanationResultDto(String term, String category, String generalMeaning) {
    }
}
