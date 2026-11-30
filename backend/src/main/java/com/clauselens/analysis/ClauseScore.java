package com.clauselens.analysis;

import java.util.List;
import java.util.Map;

/** Deterministic score output. The final score can be recomputed from the breakdown weights. */
public record ClauseScore(
        Double score,
        String category,
        boolean lowConfidence,
        String unavailableReason,
        Map<String, Double> indicatorScores,
        List<ScoreComponent> breakdown,
        List<ClauseWarning> warnings) {

    public record ScoreComponent(
            String indicator,
            Map<String, Double> rawValues,
            double normalisedValue,
            double weight,
            double contribution,
            String reason) {
    }

    /** Typed indicator, never a legal conclusion. Wording says "may be hard to follow". */
    public record ClauseWarning(String type, String message, Integer startOffset, Integer endOffset) {
    }
}
