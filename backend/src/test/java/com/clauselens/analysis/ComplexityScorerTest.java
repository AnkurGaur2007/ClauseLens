package com.clauselens.analysis;

import com.clauselens.entity.ClauseType;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class ComplexityScorerTest {

    private final ScoringConfig config = new ScoringConfig();
    private final ComplexityScorer scorer = new ComplexityScorer(config);

    @Test
    void theFinalScoreIsReproducibleFromTheBreakdown() {
        ClauseFeatures features = new ClauseFeatures(2, 40, 20.0, 30, 1, 0.2, 0.3, 2, 5.0,
                1, 3, 0.05, 1, 2, 4, 1,
                List.of(new FeatureHit("VAGUE_QUALIFIER", "reasonable", 4, 14)),
                List.of(), List.of(), List.of(), "heuristic");

        ClauseScore score = scorer.score(features, ClauseType.NUMBERED);

        double weighted = score.breakdown().stream()
                .mapToDouble(ClauseScore.ScoreComponent::contribution).sum();
        double weights = score.breakdown().stream()
                .mapToDouble(ClauseScore.ScoreComponent::weight).sum();
        assertThat(weighted / weights).isCloseTo(score.score(), within(0.01));
        assertThat(score.breakdown()).hasSize(5);
        assertThat(score.breakdown()).allSatisfy(component -> {
            assertThat(component.contribution())
                    .isCloseTo(component.normalisedValue() * component.weight(), within(0.01));
            assertThat(component.reason()).isNotBlank();
        });
        assertThat(score.category()).isIn("LOW", "MODERATE", "HIGH");
    }

    @Test
    void interpolationIsLinearAndClamped() {
        assertThat(ComplexityScorer.normalise(0, 0, 100)).isZero();
        assertThat(ComplexityScorer.normalise(50, 0, 100)).isEqualTo(50.0);
        assertThat(ComplexityScorer.normalise(100, 0, 100)).isEqualTo(100.0);
        assertThat(ComplexityScorer.normalise(-5, 0, 100)).isZero();
        assertThat(ComplexityScorer.normalise(150, 0, 100)).isEqualTo(100.0);
    }

    @Test
    void categoryBandsFollowTheConfiguredThresholds() {
        assertThat(config.category(0)).isEqualTo("LOW");
        assertThat(config.category(34.99)).isEqualTo("LOW");
        assertThat(config.category(35)).isEqualTo("MODERATE");
        assertThat(config.category(65)).isEqualTo("MODERATE");
        assertThat(config.category(65.01)).isEqualTo("HIGH");
    }

    @Test
    void headingsAreUnscoredWithAReason() {
        ClauseScore score = scorer.score(new ClauseFeatures(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                List.of(), List.of(), List.of(), List.of(), "heuristic"), ClauseType.HEADING);

        assertThat(score.score()).isNull();
        assertThat(score.category()).isNull();
        assertThat(score.unavailableReason()).contains("Heading");
    }

    @Test
    void shortClausesAreMarkedLowConfidence() {
        ClauseFeatures features = new ClauseFeatures(1, 5, 5, 5, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, List.of(), List.of(), List.of(), List.of(), "heuristic");

        ClauseScore score = scorer.score(features, ClauseType.SENTENCE);

        assertThat(score.lowConfidence()).isTrue();
        assertThat(score.warnings()).extracting(ClauseScore.ClauseWarning::type).contains("LOW_CONFIDENCE");
    }

    @Test
    void warningsCoverEveryConfiguredIndicatorWithSafeWording() {
        ClauseFeatures features = new ClauseFeatures(2, 20, 20, 40, 1, 0.2, 0.3, 3, 10.0,
                3, 3, 0.1, 2, 3, 4, 2,
                List.of(new FeatureHit("VAGUE_QUALIFIER", "reasonable", 0, 10)),
                List.of(new FeatureHit("UNSPECIFIED_REFERENCE", "said", 20, 24)),
                List.of(), List.of(), "heuristic");

        ClauseScore score = scorer.score(features, ClauseType.NUMBERED);

        assertThat(score.warnings()).extracting(ClauseScore.ClauseWarning::type).containsExactly(
                "LONG_SENTENCE", "PASSIVE_VOICE", "MULTIPLE_CONDITIONS", "MANY_CROSS_REFERENCES",
                "VAGUE_QUALIFIER", "UNSPECIFIED_REFERENCE", "UNCLEAR_PRONOUN", "HEAVY_JARGON");
        assertThat(score.warnings()).allSatisfy(warning -> {
            assertThat(warning.message()).doesNotContainIgnoringCase("unfair")
                    .doesNotContainIgnoringCase("illegal")
                    .doesNotContainIgnoringCase("suspicious")
                    .doesNotContainIgnoringCase("risky");
        });
        assertThat(score.warnings().get(4).startOffset()).isZero();
    }

    @Test
    void invalidConfigurationFailsAtStartup() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("version", "test");
        root.put("method", "test-method");
        root.put("bands", Map.of("lowMax", 35.0, "moderateMax", 65.0));
        root.put("lowConfidenceWords", 12);
        root.put("topClauses", 5);
        root.put("definedTermWeight", 0.25);
        Map<String, Object> indicators = new LinkedHashMap<>();
        indicators.put("sentenceLength", Map.of("weight", 0.2, "floor", 15.0, "ceiling", 45.0));
        indicators.put("vocabulary", Map.of("weight", 0.2, "floor", 5.0, "ceiling", 35.0));
        indicators.put("legalJargon", Map.of("weight", 0.2, "floor", 0.0, "ceiling", 15.0));
        indicators.put("structural", Map.of("weight", 0.25, "floor", 60.0, "ceiling", 10.0));
        indicators.put("referenceClarity", Map.of("weight", 0.15, "floor", 0.0, "ceiling", 3.0));
        root.put("indicators", indicators);
        root.put("warnings", Map.of("longSentenceWords", 30, "passiveVoiceCount", 2,
                "multipleConditions", 1, "crossReferences", 2, "jargonDensity", 6.0,
                "referenceHitsPerSentence", 1.5));

        assertThatThrownBy(() -> new ScoringConfig(root))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("floor");
    }
}
