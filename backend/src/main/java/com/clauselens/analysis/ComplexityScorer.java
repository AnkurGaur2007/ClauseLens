package com.clauselens.analysis;

import com.clauselens.entity.ClauseType;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The explainable complexity score: five indicators normalized by linear interpolation between a
 * configured floor (0) and ceiling (100), then combined as a weighted mean. Every reason string
 * states the measured value and the configuration it was compared against.
 */
@Component
public class ComplexityScorer {

    private final ScoringConfig config;

    public ComplexityScorer(ScoringConfig config) {
        this.config = config;
    }

    public ClauseScore score(ClauseFeatures features, ClauseType type) {
        if (type == ClauseType.HEADING) {
            return new ClauseScore(null, null, false, "Heading-only clauses are not scored.",
                    Map.of(), List.of(), List.of());
        }
        if (features.wordCount() == 0) {
            return new ClauseScore(null, null, false, "The clause contains no words to score.",
                    Map.of(), List.of(), List.of());
        }
        boolean lowConfidence = features.wordCount() < config.lowConfidenceWords();

        double longSentenceShare = features.sentenceCount() == 0 ? 0
                : (double) features.longSentenceCount() / features.sentenceCount();
        double sentenceRaw = features.averageSentenceLength() + 30.0 * longSentenceShare;
        double passiveRatio = features.sentenceCount() == 0 ? 0
                : (double) features.passiveVoiceCount() / features.sentenceCount();
        double subordinatesPerSentence = features.sentenceCount() == 0 ? 0
                : (double) features.subordinateMarkerCount() / features.sentenceCount();
        double conditionsPerSentence = features.sentenceCount() == 0 ? 0
                : (double) features.multipleConditionSentences() / features.sentenceCount();
        double referencesPer100 = features.wordCount() == 0 ? 0
                : features.crossReferenceCount() * 100.0 / features.wordCount();
        double nestingPer100 = features.wordCount() == 0 ? 0
                : features.nestingIndicatorCount() * 100.0 / features.wordCount();
        double structuralRaw = passiveRatio * 100
                + subordinatesPerSentence * 20
                + features.conjunctionDensity() * 100
                + conditionsPerSentence * 25
                + referencesPer100 * 10
                + nestingPer100 * 5;
        double referenceHits = features.vagueQualifiers().size()
                + features.unspecifiedReferences().size()
                + features.unclearPronounCount();
        double referencePerSentence = features.sentenceCount() == 0 ? referenceHits
                : referenceHits / features.sentenceCount();

        Map<String, Double> raw = new LinkedHashMap<>();
        raw.put("sentenceLength", sentenceRaw);
        raw.put("vocabulary", (features.difficultWordRatio() + features.longWordRatio()) * 50.0);
        raw.put("legalJargon", features.legalTermDensity());
        raw.put("structural", structuralRaw);
        raw.put("referenceClarity", referencePerSentence);

        Map<String, String> reasons = Map.of(
                "sentenceLength", String.format(Locale.ROOT,
                        "Average sentence length is %.1f words (long-sentence share %.0f%%); floor %.1f, ceiling %.1f.",
                        features.averageSentenceLength(), longSentenceShare * 100,
                        config.indicator("sentenceLength").floor(), config.indicator("sentenceLength").ceiling()),
                "vocabulary", String.format(Locale.ROOT,
                        "Difficult words %.0f%% and long words %.0f%% of %d words; floor %.1f, ceiling %.1f.",
                        features.difficultWordRatio() * 100, features.longWordRatio() * 100,
                        features.wordCount(), config.indicator("vocabulary").floor(),
                        config.indicator("vocabulary").ceiling()),
                "legalJargon", String.format(Locale.ROOT,
                        "Legal terms appear %.1f times per 100 words; floor %.1f, ceiling %.1f.",
                        features.legalTermDensity(), config.indicator("legalJargon").floor(),
                        config.indicator("legalJargon").ceiling()),
                "structural", String.format(Locale.ROOT,
                        "Passive voice %d times, %d subordinate markers, %d cross-references, %d conditions; "
                                + "combined raw value %.1f against floor %.1f and ceiling %.1f.",
                        features.passiveVoiceCount(), features.subordinateMarkerCount(),
                        features.crossReferenceCount(), features.multipleConditionSentences(),
                        structuralRaw, config.indicator("structural").floor(),
                        config.indicator("structural").ceiling()),
                "referenceClarity", String.format(Locale.ROOT,
                        "%d vague qualifiers, %d unspecified references and %d unclear pronouns across %d sentences "
                                + "(%.2f per sentence); floor %.1f, ceiling %.1f.",
                        features.vagueQualifiers().size(), features.unspecifiedReferences().size(),
                        features.unclearPronounCount(), features.sentenceCount(), referencePerSentence,
                        config.indicator("referenceClarity").floor(),
                        config.indicator("referenceClarity").ceiling()));

        List<ClauseScore.ScoreComponent> breakdown = new ArrayList<>();
        Map<String, Double> indicatorScores = new LinkedHashMap<>();
        double weightedSum = 0;
        double weightSum = 0;
        for (Map.Entry<String, ScoringConfig.Indicator> entry : config.indicators().entrySet()) {
            String name = entry.getKey();
            ScoringConfig.Indicator indicator = entry.getValue();
            double normalised = normalise(raw.getOrDefault(name, 0.0), indicator.floor(), indicator.ceiling());
            double contribution = normalised * indicator.weight();
            weightedSum += contribution;
            weightSum += indicator.weight();
            indicatorScores.put(name, round(normalised, 2));
            breakdown.add(new ClauseScore.ScoreComponent(name, Map.of("value", round(raw.get(name), 3)),
                    round(normalised, 2), indicator.weight(), round(contribution, 3), reasons.get(name)));
        }
        double finalScore = weightSum == 0 ? 0 : weightedSum / weightSum;
        return new ClauseScore(round(finalScore, 2), config.category(finalScore), lowConfidence, null,
                Collections.unmodifiableMap(indicatorScores), List.copyOf(breakdown),
                warnings(features, lowConfidence));
    }

    /** Linear interpolation: floor -> 0, ceiling -> 100, clamped at both ends. */
    static double normalise(double value, double floor, double ceiling) {
        if (value <= floor) {
            return 0;
        }
        if (value >= ceiling) {
            return 100;
        }
        return (value - floor) / (ceiling - floor) * 100.0;
    }

    private List<ClauseScore.ClauseWarning> warnings(ClauseFeatures features, boolean lowConfidence) {
        ScoringConfig.WarningThresholds thresholds = config.warnings();
        List<ClauseScore.ClauseWarning> warnings = new ArrayList<>();
        if (features.maxSentenceLength() > thresholds.longSentenceWords()) {
            warnings.add(new ClauseScore.ClauseWarning("LONG_SENTENCE",
                    "A sentence has " + features.maxSentenceLength()
                            + " words, which may be hard to follow.", null, null));
        }
        if (features.passiveVoiceCount() >= thresholds.passiveVoiceCount()) {
            warnings.add(new ClauseScore.ClauseWarning("PASSIVE_VOICE",
                    "Passive constructions may make it harder to see who must act.", null, null));
        }
        if (features.multipleConditionSentences() >= thresholds.multipleConditions()) {
            warnings.add(new ClauseScore.ClauseWarning("MULTIPLE_CONDITIONS",
                    "Several conditions appear in one sentence, which may be hard to follow.", null, null));
        }
        if (features.crossReferenceCount() >= thresholds.crossReferences()) {
            warnings.add(new ClauseScore.ClauseWarning("MANY_CROSS_REFERENCES",
                    "The clause points to other clauses several times, so it may be hard to follow alone.",
                    null, null));
        }
        if (!features.vagueQualifiers().isEmpty()) {
            FeatureHit hit = features.vagueQualifiers().get(0);
            warnings.add(new ClauseScore.ClauseWarning("VAGUE_QUALIFIER",
                    "The phrase \"" + hit.text() + "\" has no fixed meaning and may be hard to follow.",
                    hit.startOffset(), hit.endOffset()));
        }
        if (!features.unspecifiedReferences().isEmpty()) {
            FeatureHit hit = features.unspecifiedReferences().get(0);
            warnings.add(new ClauseScore.ClauseWarning("UNSPECIFIED_REFERENCE",
                    "The reference \"" + hit.text() + "\" points elsewhere and may be hard to follow.",
                    hit.startOffset(), hit.endOffset()));
        }
        if (features.unclearPronounCount() > 0) {
            warnings.add(new ClauseScore.ClauseWarning("UNCLEAR_PRONOUN",
                    "A sentence starts with a pronoun whose subject may be unclear.", null, null));
        }
        if (features.legalTermDensity() >= thresholds.jargonDensity()) {
            warnings.add(new ClauseScore.ClauseWarning("HEAVY_JARGON",
                    "Legal jargon is dense here, which may be hard to follow.", null, null));
        }
        if (lowConfidence) {
            warnings.add(new ClauseScore.ClauseWarning("LOW_CONFIDENCE",
                    "This clause is short, so the linguistic measures are less stable.", null, null));
        }
        return List.copyOf(warnings);
    }

    private static double round(double value, int places) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0;
        }
        double factor = Math.pow(10, places);
        return Math.round(value * factor) / factor;
    }
}
