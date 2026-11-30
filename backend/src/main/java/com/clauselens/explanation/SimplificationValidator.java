package com.clauselens.explanation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Guards simplified text: numbers, money, percentages, dates, durations, negations, modal verbs,
 * conditions and defined terms must survive unchanged. A failed check discards the simplification
 * rather than showing a version that could change an obligation.
 */
public final class SimplificationValidator {

    private static final Pattern NUMBER = Pattern.compile("\\d+(?:[.,]\\d+)*");
    private static final Pattern MONEY = Pattern.compile("[£$€]\\s?\\d[\\d,.]*");
    private static final Pattern PERCENT = Pattern.compile("\\d+(?:[.,]\\d+)*\\s?(?:%|per cent)");
    private static final Pattern DURATION = Pattern.compile(
            "\\d+\\s*(?:business\\s+)?(?:days?|weeks?|months?|years?|hours?|minutes?)", Pattern.CASE_INSENSITIVE);
    private static final Pattern DATE = Pattern.compile(
            "\\b\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}\\b|\\b\\d{4}-\\d{2}-\\d{2}\\b"
                    + "|\\b(?:January|February|March|April|May|June|July|August|September|October|November|December)"
                    + "\\s+\\d{1,2}(?:,\\s*\\d{4})?\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern DEFINED_TERM = Pattern.compile("\\b[A-Z][a-zA-Z]{2,}\\b");
    private static final List<String> MODALS = List.of("shall not", "may not", "must not", "will not",
            "cannot", "can not", "shall", "must", "may", "will");
    private static final List<String> NEGATIONS = List.of("not", "no", "never", "neither", "nor");
    private static final List<String> CONDITIONS = List.of("if", "unless", "except", "provided", "subject to");

    private SimplificationValidator() {
    }

    public static ExplanationResult.PreservationCheck check(String original, String simplified) {
        if (simplified == null || simplified.isBlank()) {
            return new ExplanationResult.PreservationCheck(false, List.of("No simplified text was produced."));
        }
        List<String> reasons = new ArrayList<>();
        compareLists("number", matches(original, NUMBER), matches(simplified, NUMBER), reasons);
        compareLists("currency amount", matches(original, MONEY), matches(simplified, MONEY), reasons);
        compareLists("percentage", matches(original, PERCENT), matches(simplified, PERCENT), reasons);
        compareLists("date", matches(original, DATE), matches(simplified, DATE), reasons);
        compareLists("duration", matches(original, DURATION), matches(simplified, DURATION), reasons);
        compareLists("negation", wordMatches(original, NEGATIONS), wordMatches(simplified, NEGATIONS), reasons);
        compareLists("modal verb", modalMatches(original), modalMatches(simplified), reasons);
        compareLists("condition", wordMatches(original, CONDITIONS), wordMatches(simplified, CONDITIONS), reasons);
        compareLists("defined term", definedTerms(original), definedTerms(simplified), reasons);
        return new ExplanationResult.PreservationCheck(reasons.isEmpty(), List.copyOf(reasons));
    }

    private static void compareLists(String label, List<String> original, List<String> simplified,
                                     List<String> reasons) {
        Map<String, Integer> expected = counts(original);
        Map<String, Integer> actual = counts(simplified);
        expected.forEach((value, count) -> {
            int found = actual.getOrDefault(value, 0);
            if (found < count) {
                reasons.add("The " + label + " \"" + value + "\" from the original is missing from the simplification.");
            }
        });
        actual.forEach((value, count) -> {
            int originalCount = expected.getOrDefault(value, count);
            if (count > originalCount) {
                reasons.add("The simplification introduces the " + label + " \"" + value + "\".");
            }
        });
    }

    private static Map<String, Integer> counts(List<String> values) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String value : values) {
            String key = value.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
            counts.merge(key, 1, Integer::sum);
        }
        return counts;
    }

    private static List<String> matches(String text, Pattern pattern) {
        List<String> found = new ArrayList<>();
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            found.add(matcher.group().replaceAll("\\s+", " ").strip());
        }
        return found;
    }

    private static List<String> wordMatches(String text, List<String> words) {
        List<String> found = new ArrayList<>();
        String lower = text.toLowerCase(Locale.ROOT);
        for (String word : words) {
            Matcher matcher = Pattern.compile("(?<![a-z])" + Pattern.quote(word) + "(?![a-z])").matcher(lower);
            while (matcher.find()) {
                found.add(word);
            }
        }
        return found;
    }

    private static List<String> modalMatches(String text) {
        List<String> found = new ArrayList<>();
        String lower = text.toLowerCase(Locale.ROOT);
        for (String modal : MODALS) {
            Matcher matcher = Pattern.compile("(?<![a-z])" + Pattern.quote(modal) + "(?![a-z])").matcher(lower);
            while (matcher.find()) {
                found.add(modal);
                lower = lower.substring(0, matcher.start()) + " ".repeat(matcher.end() - matcher.start())
                        + lower.substring(matcher.end());
                matcher = Pattern.compile("(?<![a-z])" + Pattern.quote(modal) + "(?![a-z])").matcher(lower);
            }
        }
        return found;
    }

    private static List<String> definedTerms(String text) {
        List<String> found = new ArrayList<>();
        Matcher matcher = DEFINED_TERM.matcher(text);
        while (matcher.find()) {
            boolean sentenceStart = matcher.start() == 0
                    || ".!?".indexOf(text.charAt(Math.max(0, matcher.start() - 1))) >= 0
                    || text.substring(0, matcher.start()).stripTrailing().endsWith("\n");
            if (!sentenceStart) {
                found.add(matcher.group());
            }
        }
        return found;
    }
}
