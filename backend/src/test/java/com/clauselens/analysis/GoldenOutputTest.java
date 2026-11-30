package com.clauselens.analysis;

import com.clauselens.entity.ClauseType;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Locks the scorer's public output for a fixed feature vector. Any change to weights, formulas,
 * rounding or warning order must update the golden file deliberately, and the config version.
 */
class GoldenOutputTest {

    private static final Path GOLDEN = Path.of("src", "test", "resources", "golden", "complexity-score.json");
    private static final Path GENERATED = Path.of("target", "golden-generated", "complexity-score.json");

    @Test
    void fixedFeaturesProduceTheReviewedGoldenOutput() throws IOException {
        ComplexityScorer scorer = new ComplexityScorer(new ScoringConfig());
        ClauseFeatures features = new ClauseFeatures(2, 40, 20.0, 30, 1, 0.2, 0.3, 2, 5.0,
                1, 3, 0.05, 1, 2, 4, 1,
                List.of(new FeatureHit("VAGUE_QUALIFIER", "reasonable", 4, 14)),
                List.of(), List.of(), List.of(), "heuristic");

        ClauseScore score = scorer.score(features, ClauseType.NUMBERED);
        String actual = canonical(score);

        if (!Files.exists(GOLDEN)) {
            Files.createDirectories(GENERATED.getParent());
            Files.writeString(GENERATED, actual);
            throw new AssertionError("Golden file missing. Copy " + GENERATED.toAbsolutePath()
                    + " to " + GOLDEN.toAbsolutePath() + " after review.");
        }

        assertThat(actual).isEqualTo(Files.readString(GOLDEN).replace("\r\n", "\n"));
    }

    private static String canonical(ClauseScore score) {
        StringBuilder out = new StringBuilder();
        out.append("{\n");
        out.append("  \"configVersion\": \"").append(new ScoringConfig().version()).append("\",\n");
        out.append("  \"methodName\": \"").append(new ScoringConfig().method()).append("\",\n");
        out.append("  \"score\": ").append(format(score.score())).append(",\n");
        out.append("  \"category\": \"").append(score.category()).append("\",\n");
        out.append("  \"lowConfidence\": ").append(score.lowConfidence()).append(",\n");
        out.append("  \"warnings\": [");
        for (int i = 0; i < score.warnings().size(); i++) {
            ClauseScore.ClauseWarning warning = score.warnings().get(i);
            out.append(i == 0 ? "\n" : ",\n")
                    .append("    \"").append(warning.type()).append("\"");
        }
        out.append(score.warnings().isEmpty() ? "],\n" : "\n  ],\n");
        out.append("  \"breakdown\": [\n");
        for (int i = 0; i < score.breakdown().size(); i++) {
            ClauseScore.ScoreComponent component = score.breakdown().get(i);
            out.append("    {\"indicator\": \"").append(component.indicator())
                    .append("\", \"normalisedValue\": ").append(format(component.normalisedValue()))
                    .append(", \"weight\": ").append(format(component.weight()))
                    .append(", \"contribution\": ").append(format(component.contribution()))
                    .append("}").append(i == score.breakdown().size() - 1 ? "\n" : ",\n");
        }
        out.append("  ]\n}\n");
        return out.toString();
    }

    private static String format(Double value) {
        if (value == null) {
            return "null";
        }
        return String.format(Locale.ROOT, "%.4f", value);
    }
}
