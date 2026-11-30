package com.clauselens.analysis;

import java.util.Locale;
import java.util.Map;

/**
 * Heuristic English syllable counter: count vowel groups, then apply silent-e, -ed and -es rules and
 * a small exception dictionary. Measured accuracy against a hand-checked list is recorded in
 * docs/DECISIONS.md; it is an estimate, not a pronunciation dictionary.
 */
public final class Syllables {

    private static final Map<String, Integer> EXCEPTIONS = Map.ofEntries(
            Map.entry("queue", 1),
            Map.entry("people", 2),
            Map.entry("business", 2),
            Map.entry("every", 2),
            Map.entry("fire", 1),
            Map.entry("hour", 1),
            Map.entry("our", 1),
            Map.entry("science", 2),
            Map.entry("quiet", 2),
            Map.entry("create", 2),
            Map.entry("being", 2),
            Map.entry("doing", 2),
            Map.entry("rhythm", 2),
            Map.entry("centre", 2),
            Map.entry("theatre", 2),
            Map.entry("poem", 2),
            Map.entry("poet", 2),
            Map.entry("real", 2),
            Map.entry("cereal", 3),
            Map.entry("museum", 3),
            Map.entry("vegetable", 4),
            Map.entry("comfortable", 4),
            Map.entry("temperature", 4),
            Map.entry("literature", 4));

    private Syllables() {
    }

    public static int count(String word) {
        if (word == null) {
            return 0;
        }
        String value = word.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
        if (value.isEmpty()) {
            return 0;
        }
        Integer exception = EXCEPTIONS.get(value);
        if (exception != null) {
            return exception;
        }
        int groups = 0;
        boolean previousVowel = false;
        for (int i = 0; i < value.length(); i++) {
            boolean vowel = isVowel(value.charAt(i));
            if (vowel && !previousVowel) {
                groups++;
            }
            previousVowel = vowel;
        }
        if (groups == 0) {
            return 1;
        }
        if (value.endsWith("e") && !value.endsWith("le") && groups > 1) {
            char before = value.charAt(value.length() - 2);
            if (!isVowel(before)) {
                groups--;
            }
        }
        if (value.endsWith("ed") && !value.endsWith("ted") && !value.endsWith("ded") && groups > 1) {
            groups--;
        }
        if (value.endsWith("es") && groups > 1
                && !value.endsWith("ses") && !value.endsWith("zes") && !value.endsWith("ches")
                && !value.endsWith("shes") && !value.endsWith("xes") && !value.endsWith("ges")) {
            groups--;
        }
        return Math.max(1, groups);
    }

    private static boolean isVowel(char c) {
        return c == 'a' || c == 'e' || c == 'i' || c == 'o' || c == 'u' || c == 'y';
    }
}
