package com.clauselens.analysis;

import java.util.List;

/**
 * Deterministic linguistic measurements for one clause. Indicator hits are signals of linguistic
 * difficulty, not proof of legal ambiguity. {@code nlpBackend} records which implementation produced
 * the sentence/token/POS results so runs stay comparable.
 */
public record ClauseFeatures(
        int sentenceCount,
        int wordCount,
        double averageSentenceLength,
        int maxSentenceLength,
        int longSentenceCount,
        double longWordRatio,
        double difficultWordRatio,
        int legalTermCount,
        double legalTermDensity,
        int passiveVoiceCount,
        int subordinateMarkerCount,
        double conjunctionDensity,
        int multipleConditionSentences,
        int crossReferenceCount,
        int nestingIndicatorCount,
        int unclearPronounCount,
        List<FeatureHit> vagueQualifiers,
        List<FeatureHit> unspecifiedReferences,
        List<FeatureHit> crossReferences,
        List<FeatureHit> legalTerms,
        String nlpBackend) {
}
