package com.clauselens.analysis;

import java.util.List;

/**
 * Readability scores. Scores are null (never NaN) when the text has no words or no sentences, with
 * an explanation in {@code unavailableReason}. They describe readability of general English prose,
 * not legal effect.
 */
public record ReadabilityResult(
        Double fleschReadingEase,
        Double fleschKincaidGrade,
        int wordCount,
        int sentenceCount,
        int syllableCount,
        String unavailableReason,
        List<String> warnings) {

    public static ReadabilityResult unavailable(int words, int sentences, String reason, List<String> warnings) {
        return new ReadabilityResult(null, null, words, sentences, 0, reason, List.copyOf(warnings));
    }
}
