package com.clauselens.analysis;

import com.clauselens.nlp.PosTagger;
import com.clauselens.nlp.SentenceSplitter;
import com.clauselens.nlp.TaggedToken;
import com.clauselens.nlp.Tokenizer;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Deterministic, rule-based feature extraction for one clause.
 *
 * <p>Vague qualifiers, unspecified references and unclear pronouns are <em>indicators</em> of
 * linguistic difficulty; they are not proof that a clause is legally ambiguous. All phrase lists live
 * in analysis/phrases.txt so they can be reviewed without editing code.
 */
@Component
public class ClauseFeatureExtractor {

    private static final int DEFAULT_LONG_SENTENCE_WORDS = 30;
    private static final int LONG_WORD_CHARACTERS = 12;
    private static final int LONG_WORD_SYLLABLES = 3;

    private static final Pattern CROSS_REFERENCE = Pattern.compile(
            "(?i)\\b(clause|section|schedule|paragraph)\\s*(\\d+(?:\\.\\d+)*|[A-Z]|\\([a-z0-9]+\\))");
    private static final Pattern PRONOUN_START = Pattern.compile(
            "^(it|this|that|they|such)\\b", Pattern.CASE_INSENSITIVE);
    private static final Set<String> FUNCTION_WORDS = Set.of(
            "the", "a", "an", "and", "or", "of", "to", "in", "on", "at", "by", "for", "with", "from",
            "is", "are", "was", "were", "be", "been", "shall", "may", "must", "will", "would", "can",
            "has", "have", "had", "not", "no", "if", "unless", "that", "this", "it", "as", "which");

    private final SentenceSplitter sentenceSplitter;
    private final Tokenizer tokenizer;
    private final PosTagger posTagger;
    private final CommonWordList commonWords;
    private final PhraseLexicon phrases;
    private final int longSentenceWords;

    public ClauseFeatureExtractor(SentenceSplitter sentenceSplitter, Tokenizer tokenizer,
                                  PosTagger posTagger, CommonWordList commonWords, PhraseLexicon phrases) {
        this(sentenceSplitter, tokenizer, posTagger, commonWords, phrases, DEFAULT_LONG_SENTENCE_WORDS);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public ClauseFeatureExtractor(SentenceSplitter sentenceSplitter, Tokenizer tokenizer,
                                  PosTagger posTagger, CommonWordList commonWords, PhraseLexicon phrases,
                                  @org.springframework.beans.factory.annotation.Value(
                                          "${clauselens.analysis.long-sentence-words:30}") int longSentenceWords) {
        this.sentenceSplitter = sentenceSplitter;
        this.tokenizer = tokenizer;
        this.posTagger = posTagger;
        this.commonWords = commonWords;
        this.phrases = phrases;
        this.longSentenceWords = longSentenceWords;
    }

    public ClauseFeatures extract(String text, List<LegalTermMatcher.Entry> terms) {
        List<String> sentences = sentenceSplitter.split(text);
        List<String> words = tokenizer.tokenize(text).stream()
                .filter(token -> token.chars().anyMatch(Character::isLetter))
                .toList();
        int wordCount = words.size();
        List<Integer> sentenceLengths = sentences.stream()
                .map(sentence -> (int) tokenizer.tokenize(sentence).stream()
                        .filter(token -> token.chars().anyMatch(Character::isLetter))
                        .count())
                .toList();
        int maxSentence = sentenceLengths.stream().mapToInt(Integer::intValue).max().orElse(0);
        long longSentences = sentenceLengths.stream().filter(length -> length > longSentenceWords).count();
        double average = sentences.isEmpty() ? 0.0 : (double) wordCount / sentences.size();

        long longWords = words.stream()
                .filter(word -> Syllables.count(word) >= LONG_WORD_SYLLABLES
                        || word.replaceAll("[^\\p{L}]", "").length() >= LONG_WORD_CHARACTERS)
                .count();
        long difficultWords = words.stream()
                .map(word -> word.toLowerCase(Locale.ROOT))
                .filter(word -> word.length() > 2 && !commonWords.contains(word))
                .count();

        List<LegalTermMatcher.TermHit> termHits = LegalTermMatcher.find(text, terms);
        List<LegalTermMatcher.TermHit> jargon = termHits.stream()
                .filter(hit -> "JARGON".equals(hit.kind()))
                .toList();

        int passive = 0;
        for (String sentence : sentences) {
            List<TaggedToken> tagged = posTagger.tag(tokenizer.tokenize(sentence));
            for (int i = 0; i < tagged.size(); i++) {
                String tag = tagged.get(i).tag();
                if (!tag.startsWith("VB")) {
                    continue;
                }
                String token = tagged.get(i).token().toLowerCase(Locale.ROOT);
                boolean be = Set.of("is", "are", "was", "were", "be", "been", "being", "am").contains(token);
                if (!be) {
                    continue;
                }
                int limit = Math.min(tagged.size(), i + 4);
                for (int j = i + 1; j < limit; j++) {
                    if ("VBN".equals(tagged.get(j).tag())) {
                        passive++;
                        break;
                    }
                }
            }
        }

        int subordinate = countPhrases(text, phrases.subordinateMarkers());
        int conjunctions = (int) words.stream()
                .map(word -> word.toLowerCase(Locale.ROOT))
                .filter(word -> word.equals("and") || word.equals("or"))
                .count();
        int multipleCondition = 0;
        for (String sentence : sentences) {
            String lower = sentence.toLowerCase(Locale.ROOT);
            long distinct = phrases.conditionMarkers().stream().filter(lower::contains).count();
            if (distinct >= 2) {
                multipleCondition++;
            }
        }

        List<FeatureHit> crossReferences = new ArrayList<>();
        Matcher reference = CROSS_REFERENCE.matcher(text);
        while (reference.find()) {
            crossReferences.add(new FeatureHit("CROSS_REFERENCE", reference.group(),
                    reference.start(), reference.end()));
        }
        int nesting = countChar(text, '(') + countChar(text, ';');
        int unclearPronouns = countUnclearPronouns(sentences);

        return new ClauseFeatures(
                sentences.size(),
                wordCount,
                round(average),
                maxSentence,
                (int) longSentences,
                ratio(longWords, wordCount),
                ratio(difficultWords, wordCount),
                jargon.size(),
                wordCount == 0 ? 0.0 : round(jargon.size() * 100.0 / wordCount),
                passive,
                subordinate,
                ratio(conjunctions, wordCount),
                multipleCondition,
                crossReferences.size(),
                nesting,
                unclearPronouns,
                hits(text, phrases.vagueQualifiers(), "VAGUE_QUALIFIER"),
                hits(text, phrases.unspecifiedReferences(), "UNSPECIFIED_REFERENCE"),
                crossReferences,
                termHits.stream()
                        .map(hit -> new FeatureHit(hit.kind(), hit.matchedText(), hit.startOffset(), hit.endOffset()))
                        .toList(),
                sentenceSplitter.backend());
    }

    private int countPhrases(String text, List<String> phrasesToFind) {
        return hits(text, phrasesToFind, "MARKER").size();
    }

    private List<FeatureHit> hits(String text, List<String> phrasesToFind, String type) {
        if (phrasesToFind.isEmpty()) {
            return List.of();
        }
        String alternation = phrasesToFind.stream()
                .sorted(Comparator.comparingInt(String::length).reversed())
                .map(Pattern::quote)
                .collect(Collectors.joining("|"));
        Pattern pattern = Pattern.compile("(?i)(?<![\\p{L}])(" + alternation + ")(?![\\p{L}])");
        Matcher matcher = pattern.matcher(text);
        List<FeatureHit> found = new ArrayList<>();
        while (matcher.find()) {
            found.add(new FeatureHit(type, matcher.group(), matcher.start(), matcher.end()));
        }
        return found;
    }

    private int countUnclearPronouns(List<String> sentences) {
        int count = 0;
        for (int i = 1; i < sentences.size(); i++) {
            Matcher matcher = PRONOUN_START.matcher(sentences.get(i).strip());
            if (!matcher.find()) {
                continue;
            }
            boolean nounInPrevious = tokenizer.tokenize(sentences.get(i - 1).toLowerCase(Locale.ROOT)).stream()
                    .anyMatch(token -> !FUNCTION_WORDS.contains(token) && token.length() > 2);
            if (!nounInPrevious) {
                count++;
            }
        }
        return count;
    }

    private static int countChar(String text, char target) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == target) {
                count++;
            }
        }
        return count;
    }

    private static double ratio(long numerator, int denominator) {
        return denominator == 0 ? 0.0 : round((double) numerator / denominator);
    }

    private static double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }
}
