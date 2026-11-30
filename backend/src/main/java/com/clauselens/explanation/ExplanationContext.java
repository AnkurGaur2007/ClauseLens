package com.clauselens.explanation;

import com.clauselens.analysis.ClauseFeatures;
import com.clauselens.analysis.ClauseScore;
import com.clauselens.analysis.ReadabilityResult;

import java.util.List;

/** Everything a provider may use. Definitions are general meanings, not legal advice. */
public record ExplanationContext(
        String originalText,
        ClauseFeatures features,
        ClauseScore score,
        ReadabilityResult readability,
        List<DetectedTermView> terms) {

    public record DetectedTermView(String term, String category, String definition,
                                   int startOffset, int endOffset) {
    }
}
