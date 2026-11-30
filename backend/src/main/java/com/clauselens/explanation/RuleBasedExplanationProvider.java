package com.clauselens.explanation;

import com.clauselens.analysis.ClauseScore;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic baseline explanation. Simplification only applies unambiguous replacements and safe
 * punctuation splits. Passive-voice rewriting and condition reordering are deliberately not
 * attempted: without a parser they risk changing who must do what, so the original wording stays.
 */
@Component
public class RuleBasedExplanationProvider implements ExplanationProvider {

    public static final String ID = "rule-based-v1";

    private static final Pattern SENTENCE_BOUNDARY = Pattern.compile("(?<=[.!?])\\s+");

    private final Map<String, String> equivalents;

    @SuppressWarnings("unchecked")
    public RuleBasedExplanationProvider() {
        Map<String, String> loaded = new LinkedHashMap<>();
        try (InputStream input = new ClassPathResource("explanation/plain-equivalents.yml").getInputStream()) {
            Map<String, Object> root = new Yaml().load(input);
            root.forEach((key, value) -> loaded.put(String.valueOf(key).toLowerCase(Locale.ROOT),
                    String.valueOf(value)));
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read explanation/plain-equivalents.yml", ex);
        }
        this.equivalents = Map.copyOf(loaded);
    }

    @Override
    public ExplanationResult explain(ExplanationContext context) {
        String whyHard = whyHard(context);
        List<ExplanationResult.KeyTerm> keyTerms = context.terms().stream()
                .map(term -> new ExplanationResult.KeyTerm(term.term(), term.category(), term.definition()))
                .distinct()
                .toList();

        String candidate = simplify(context.originalText());
        String simplified = null;
        ExplanationResult.PreservationCheck check;
        if (candidate.equals(context.originalText())) {
            check = new ExplanationResult.PreservationCheck(true,
                    List.of("No safe simplification was applied; the original wording is unchanged."));
        } else {
            check = SimplificationValidator.check(context.originalText(), candidate);
            if (check.passed()) {
                simplified = candidate;
            }
        }
        return new ExplanationResult(whyHard, keyTerms, simplified, ID, check, ExplanationResult.DISCLAIMER);
    }

    private String whyHard(ExplanationContext context) {
        List<String> reasons = new ArrayList<>();
        if (context.score() != null) {
            context.score().warnings().stream().map(ClauseScore.ClauseWarning::message).forEach(reasons::add);
            if (reasons.isEmpty()) {
                context.score().breakdown().stream()
                        .max(java.util.Comparator.comparingDouble(ClauseScore.ScoreComponent::contribution))
                        .ifPresent(component -> reasons.add(component.reason()));
            }
        }
        if (!context.terms().isEmpty()) {
            reasons.add("The clause uses " + context.terms().size() + " legal term"
                    + (context.terms().size() == 1 ? "" : "s")
                    + " with a general meaning that may differ in your specific agreement.");
        }
        if (reasons.isEmpty()) {
            reasons.add("No specific difficulty indicator was triggered for this clause.");
        }
        return String.join(" ", reasons);
    }

    /** Replace known archaisms and split safe boundaries; everything else is left untouched. */
    private String simplify(String text) {
        String result = text;
        for (Map.Entry<String, String> entry : equivalents.entrySet()) {
            Matcher matcher = Pattern.compile("(?i)(?<![\\p{L}])" + Pattern.quote(entry.getKey()) + "(?![\\p{L}])")
                    .matcher(result);
            StringBuilder replaced = new StringBuilder();
            while (matcher.find()) {
                String value = entry.getValue();
                if (Character.isUpperCase(matcher.group().charAt(0))) {
                    value = Character.toUpperCase(value.charAt(0)) + value.substring(1);
                }
                matcher.appendReplacement(replaced, Matcher.quoteReplacement(value));
            }
            matcher.appendTail(replaced);
            result = replaced.toString();
        }
        result = result.replaceAll(";\\s*", ". ");
        result = result.replaceAll("(?i), and provided that ", ". Provided that ");
        // A new sentence starts with a capital letter.
        Matcher sentence = Pattern.compile("(?<=\\. )([a-z])").matcher(result);
        result = sentence.replaceAll(match -> match.group(0).toUpperCase(Locale.ROOT));
        return result.replaceAll("\\s+", " ").strip();
    }

    @Override
    public String id() {
        return ID;
    }
}
