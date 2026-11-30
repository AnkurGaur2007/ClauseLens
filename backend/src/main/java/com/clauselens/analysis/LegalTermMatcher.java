package com.clauselens.analysis;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Case-insensitive, word-boundary aware legal-term matcher.
 *
 * <p>Longest match wins ("force majeure" beats "force"), each surface form is reported once per
 * occurrence, and a capitalised form preceded by "the" is classified as a DEFINED_TERM rather than
 * jargon. Definitions are general meanings that may differ in a specific agreement.
 */
public final class LegalTermMatcher {

    public record Entry(String term, List<String> aliases, String category) {
    }

    public record TermHit(String term, String matchedText, String category, String kind,
                          int startOffset, int endOffset) {
    }

    private LegalTermMatcher() {
    }

    public static List<TermHit> find(String text, List<Entry> entries) {
        if (text == null || text.isBlank() || entries.isEmpty()) {
            return List.of();
        }
        Map<String, Entry> forms = new LinkedHashMap<>();
        for (Entry entry : entries) {
            register(forms, entry.term(), entry);
            for (String alias : entry.aliases()) {
                register(forms, alias, entry);
            }
            String term = entry.term();
            if (!term.contains(" ") && !term.endsWith("s")) {
                register(forms, term + "s", entry);
            }
            for (String alias : entry.aliases()) {
                if (!alias.contains(" ") && !alias.endsWith("s")) {
                    register(forms, alias + "s", entry);
                }
            }
        }
        if (forms.isEmpty()) {
            return List.of();
        }
        String alternation = forms.keySet().stream()
                .sorted(Comparator.comparingInt(String::length).reversed())
                .map(Pattern::quote)
                .collect(Collectors.joining("|"));
        Pattern pattern = Pattern.compile("(?i)(?<![\\p{L}\\p{N}])(" + alternation + ")(?![\\p{L}\\p{N}])");
        Matcher matcher = pattern.matcher(text);

        List<TermHit> raw = new ArrayList<>();
        while (matcher.find()) {
            Entry entry = forms.get(matcher.group().toLowerCase(Locale.ROOT));
            if (entry == null) {
                continue;
            }
            String kind = isDefinedTerm(text, matcher.start(), matcher.group()) ? "DEFINED_TERM" : "JARGON";
            raw.add(new TermHit(entry.term(), matcher.group(), entry.category(), kind,
                    matcher.start(), matcher.end()));
        }
        raw.sort(Comparator.comparingInt(TermHit::startOffset)
                .thenComparing(Comparator.comparingInt((TermHit hit) -> hit.endOffset()
                        - hit.startOffset()).reversed()));
        List<TermHit> accepted = new ArrayList<>();
        int lastEnd = -1;
        for (TermHit hit : raw) {
            if (hit.startOffset() >= lastEnd) {
                accepted.add(hit);
                lastEnd = hit.endOffset();
            }
        }
        return accepted;
    }

    private static void register(Map<String, Entry> forms, String form, Entry entry) {
        String value = form.strip();
        if (value.length() >= 2) {
            forms.putIfAbsent(value.toLowerCase(Locale.ROOT), entry);
        }
    }

    private static boolean isDefinedTerm(String text, int start, String matched) {
        if (matched.isEmpty() || !Character.isUpperCase(matched.charAt(0))) {
            return false;
        }
        String before = text.substring(0, start).stripTrailing();
        if (!before.toLowerCase(Locale.ROOT).endsWith("the")) {
            return false;
        }
        int index = before.length() - 3;
        return index == 0 || !Character.isLetter(before.charAt(index - 1));
    }
}
