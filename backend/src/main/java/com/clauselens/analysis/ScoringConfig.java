package com.clauselens.analysis;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Loads and validates the versioned scoring configuration at startup. Invalid weights, unordered
 * bands, or floor >= ceiling stop the application rather than silently changing scores.
 */
@Component
public class ScoringConfig {

    public record Indicator(double weight, double floor, double ceiling) {
    }

    public record WarningThresholds(int longSentenceWords, int passiveVoiceCount, int multipleConditions,
                                    int crossReferences, double jargonDensity, double referenceHitsPerSentence) {
    }

    private final String version;
    private final String method;
    private final Map<String, Indicator> indicators;
    private final double lowMax;
    private final double moderateMax;
    private final int lowConfidenceWords;
    private final int topClauses;
    private final double definedTermWeight;
    private final WarningThresholds warningThresholds;

    public ScoringConfig() {
        this(load());
    }

    @SuppressWarnings("unchecked")
    public ScoringConfig(Map<String, Object> root) {
        this.version = String.valueOf(root.get("version"));
        this.method = String.valueOf(root.get("method"));
        Map<String, Object> bands = (Map<String, Object>) root.get("bands");
        this.lowMax = number(bands.get("lowMax"));
        this.moderateMax = number(bands.get("moderateMax"));
        this.lowConfidenceWords = (int) number(root.get("lowConfidenceWords"));
        this.topClauses = (int) number(root.get("topClauses"));
        this.definedTermWeight = number(root.get("definedTermWeight"));

        Map<String, Object> rawIndicators = (Map<String, Object>) root.get("indicators");
        Map<String, Indicator> loaded = new LinkedHashMap<>();
        rawIndicators.forEach((name, value) -> {
            Map<String, Object> item = (Map<String, Object>) value;
            loaded.put(name, new Indicator(number(item.get("weight")), number(item.get("floor")),
                    number(item.get("ceiling"))));
        });
        // Keep the file's indicator order: Map.copyOf does not promise one, which made the
        // breakdown and the methodology list vary between JVM runs for identical input.
        this.indicators = Collections.unmodifiableMap(loaded);

        Map<String, Object> warnings = (Map<String, Object>) root.get("warnings");
        this.warningThresholds = new WarningThresholds(
                (int) number(warnings.get("longSentenceWords")),
                (int) number(warnings.get("passiveVoiceCount")),
                (int) number(warnings.get("multipleConditions")),
                (int) number(warnings.get("crossReferences")),
                number(warnings.get("jargonDensity")),
                number(warnings.get("referenceHitsPerSentence")));

        validate();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> load() {
        try (InputStream input = new ClassPathResource("scoring-config.yml").getInputStream()) {
            return new Yaml().load(input);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read scoring-config.yml", ex);
        }
    }

    private void validate() {
        if (version.isBlank() || method.isBlank()) {
            throw new IllegalStateException("scoring-config.yml needs a version and method name.");
        }
        if (!(lowMax > 0 && lowMax < moderateMax && moderateMax < 100)) {
            throw new IllegalStateException("scoring-config.yml bands must satisfy 0 < lowMax < moderateMax < 100.");
        }
        if (indicators.size() != 5) {
            throw new IllegalStateException("scoring-config.yml must define exactly five indicators.");
        }
        double totalWeight = 0;
        for (Map.Entry<String, Indicator> entry : indicators.entrySet()) {
            Indicator indicator = entry.getValue();
            if (indicator.weight() < 0) {
                throw new IllegalStateException("Indicator weights must be >= 0: " + entry.getKey());
            }
            if (!(indicator.floor() < indicator.ceiling())) {
                throw new IllegalStateException("Indicator floor must be below its ceiling: " + entry.getKey());
            }
            totalWeight += indicator.weight();
        }
        if (totalWeight <= 0) {
            throw new IllegalStateException("At least one indicator weight must be positive.");
        }
    }

    private static double number(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        return Double.parseDouble(String.valueOf(value));
    }

    public String version() {
        return version;
    }

    public String method() {
        return method;
    }

    public Indicator indicator(String name) {
        Indicator indicator = indicators.get(name);
        if (indicator == null) {
            throw new IllegalArgumentException("Unknown scoring indicator: " + name);
        }
        return indicator;
    }

    public Map<String, Indicator> indicators() {
        return indicators;
    }

    public double lowMax() {
        return lowMax;
    }

    public double moderateMax() {
        return moderateMax;
    }

    public int lowConfidenceWords() {
        return lowConfidenceWords;
    }

    public int topClauses() {
        return topClauses;
    }

    public double definedTermWeight() {
        return definedTermWeight;
    }

    public WarningThresholds warnings() {
        return warningThresholds;
    }

    public String category(double score) {
        if (score < lowMax) {
            return "LOW";
        }
        return score <= moderateMax ? "MODERATE" : "HIGH";
    }
}
