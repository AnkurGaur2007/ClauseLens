package com.clauselens.nlp;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Deterministic abbreviation-aware sentence splitter used when the OpenNLP models are not installed.
 * It is deliberately conservative: a full stop ends a sentence only when it is followed by
 * whitespace and a likely sentence start (capital letter, digit, or opening quote). Known
 * abbreviations suppress the split.
 */
public class HeuristicSentenceSplitter implements SentenceSplitter {

    private static final Set<String> ABBREVIATIONS = Set.of(
            "inc", "ltd", "co", "corp", "plc", "llp", "no", "nos", "cl", "art", "sec", "para", "pp",
            "e.g", "i.e", "etc", "vs", "mr", "mrs", "ms", "dr", "prof", "st", "jan", "feb", "mar",
            "apr", "jun", "jul", "aug", "sep", "sept", "oct", "nov", "dec", "fig", "ch", "p", "al");

    @Override
    public List<String> split(String text) {
        List<String> sentences = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return sentences;
        }
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '.' && c != '!' && c != '?') {
                continue;
            }
            int next = i + 1;
            while (next < text.length() && Character.isWhitespace(text.charAt(next))) {
                next++;
            }
            if (next >= text.length()) {
                add(sentences, text, start, text.length());
                start = text.length();
                break;
            }
            if (next == i + 1) {
                continue; // no whitespace after punctuation: "4.2", "e.g." inside a token
            }
            if (c == '.' && isAbbreviation(text, i)) {
                continue;
            }
            char following = text.charAt(next);
            if (!(Character.isUpperCase(following) || Character.isDigit(following)
                    || following == '"' || following == '\'' || following == '(')) {
                continue;
            }
            add(sentences, text, start, i + 1);
            start = next;
            i = next - 1;
        }
        if (start < text.length()) {
            add(sentences, text, start, text.length());
        }
        return sentences;
    }

    private boolean isAbbreviation(String text, int dotIndex) {
        int end = dotIndex;
        int begin = end;
        while (begin > 0 && (Character.isLetter(text.charAt(begin - 1)) || text.charAt(begin - 1) == '.')) {
            begin--;
        }
        String token = text.substring(begin, end).toLowerCase(Locale.ROOT);
        return ABBREVIATIONS.contains(token);
    }

    private void add(List<String> sentences, String text, int start, int end) {
        String value = text.substring(start, end).strip();
        if (!value.isEmpty()) {
            sentences.add(value);
        }
    }

    @Override
    public String backend() {
        return "heuristic";
    }
}
