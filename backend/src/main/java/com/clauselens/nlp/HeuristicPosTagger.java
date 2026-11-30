package com.clauselens.nlp;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Small rule-based tagger. It only needs to be good enough for the passive-voice indicator:
 * a form of "be" followed by a past-participle-looking word. It is not a general POS tagger.
 */
public class HeuristicPosTagger implements PosTagger {

    private static final Set<String> BE_FORMS = Set.of("is", "are", "was", "were", "be", "been", "being", "am");
    private static final Set<String> DETERMINERS = Set.of("the", "a", "an", "this", "that", "these", "those");
    private static final Set<String> PRONOUNS = Set.of("it", "they", "we", "you", "he", "she", "i", "them", "us");
    private static final Set<String> PREPOSITIONS = Set.of(
            "of", "in", "on", "at", "by", "for", "with", "to", "from", "under", "over", "within", "without",
            "during", "after", "before", "between", "against", "about", "as");
    private static final Set<String> IRREGULAR_PARTICIPLES = Set.of(
            "paid", "made", "given", "taken", "written", "held", "done", "known", "shown", "seen",
            "brought", "kept", "left", "lost", "met", "sent", "told", "thought", "understood", "borne",
            "begun", "broken", "chosen", "driven", "forgotten", "gone", "grown", "hidden", "spoken",
            "sworn", "torn", "worn", "withdrawn");
    private static final Set<String> CONJUNCTIONS = Set.of(
            "and", "or", "but", "if", "unless", "although", "whereas", "while", "because", "so", "nor");

    @Override
    public List<TaggedToken> tag(List<String> tokens) {
        List<TaggedToken> tagged = new ArrayList<>(tokens.size());
        for (String token : tokens) {
            tagged.add(new TaggedToken(token, tagOf(token)));
        }
        return tagged;
    }

    private String tagOf(String token) {
        String lower = token.toLowerCase(Locale.ROOT);
        if (BE_FORMS.contains(lower)) {
            return "VBZ";
        }
        if (DETERMINERS.contains(lower)) {
            return "DT";
        }
        if (PRONOUNS.contains(lower)) {
            return "PRP";
        }
        if (PREPOSITIONS.contains(lower)) {
            return "IN";
        }
        if (CONJUNCTIONS.contains(lower)) {
            return "CC";
        }
        if (IRREGULAR_PARTICIPLES.contains(lower)) {
            return "VBN";
        }
        if (lower.endsWith("ed") && lower.length() > 3) {
            return "VBN";
        }
        if (lower.endsWith("en") && lower.length() > 4 && !lower.endsWith("men")) {
            return "VBN";
        }
        return "NN";
    }

    @Override
    public String backend() {
        return "heuristic";
    }
}
