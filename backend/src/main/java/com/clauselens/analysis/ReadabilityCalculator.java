package com.clauselens.analysis;

import com.clauselens.nlp.SentenceSplitter;
import com.clauselens.nlp.Tokenizer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Flesch Reading Ease and Flesch-Kincaid Grade Level.
 *
 * <pre>
 * FRE  = 206.835 - 1.015 * (words / sentences) - 84.6 * (syllables / words)
 * FKGL = 0.39    * (words / sentences) + 11.8 * (syllables / words) - 15.59
 * </pre>
 *
 * Document-level scores are computed over the whole text, not by averaging clause scores: both
 * formulas are non-linear in sentence length, so an average of clause values changes the weights and
 * does not equal the score of the document. Limitations: English only, calibrated on general prose
 * rather than legal drafting, and unstable on very short clauses.
 */
@org.springframework.stereotype.Component
public class ReadabilityCalculator {

    private static final Set<String> ENGLISH_STOPWORDS = Set.of(
            "the", "and", "of", "to", "a", "in", "is", "it", "that", "for", "on", "with", "as", "this",
            "be", "are", "was", "were", "by", "or", "an", "at", "from", "which", "not", "shall", "may");

    private final SentenceSplitter sentenceSplitter;
    private final Tokenizer tokenizer;

    public ReadabilityCalculator(SentenceSplitter sentenceSplitter, Tokenizer tokenizer) {
        this.sentenceSplitter = sentenceSplitter;
        this.tokenizer = tokenizer;
    }

    public ReadabilityResult calculate(String text) {
        if (text == null || text.isBlank()) {
            return ReadabilityResult.unavailable(0, 0, "There is no text to score.", List.of());
        }
        List<String> sentences = sentenceSplitter.split(text);
        List<String> words = tokenizer.tokenize(text).stream()
                .filter(token -> token.chars().anyMatch(Character::isLetter))
                .toList();
        List<String> warnings = new ArrayList<>();
        if (words.isEmpty()) {
            return ReadabilityResult.unavailable(0, sentences.size(),
                    "No word-like tokens were found, so readability cannot be calculated.", warnings);
        }
        if (sentences.isEmpty()) {
            return ReadabilityResult.unavailable(words.size(), 0,
                    "No sentence boundaries were found, so readability cannot be calculated.", warnings);
        }
        int syllables = words.stream().mapToInt(Syllables::count).sum();
        double wordsPerSentence = (double) words.size() / sentences.size();
        double syllablesPerWord = (double) syllables / words.size();
        double fre = 206.835 - 1.015 * wordsPerSentence - 84.6 * syllablesPerWord;
        double fkgl = 0.39 * wordsPerSentence + 11.8 * syllablesPerWord - 15.59;

        long englishHits = words.stream()
                .map(word -> word.toLowerCase(Locale.ROOT))
                .filter(ENGLISH_STOPWORDS::contains)
                .count();
        double stopwordRatio = (double) englishHits / words.size();
        if (stopwordRatio < 0.10) {
            warnings.add("This text may not be English; readability scores are calibrated for English only.");
        }
        if (words.size() < 30) {
            warnings.add("Very short text: readability scores are unstable below about 30 words.");
        }
        return new ReadabilityResult(round(fre), round(fkgl), words.size(), sentences.size(), syllables,
                null, List.copyOf(warnings));
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
