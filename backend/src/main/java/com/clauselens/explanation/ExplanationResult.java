package com.clauselens.explanation;

import java.util.List;

/** Original and simplified text are always separate fields; they are never merged. */
public record ExplanationResult(
        String whyHard,
        List<KeyTerm> keyTerms,
        String simplifiedText,
        String generatedBy,
        PreservationCheck preservationCheck,
        String disclaimer) {

    public record KeyTerm(String term, String category, String generalMeaning) {
    }

    public record PreservationCheck(boolean passed, List<String> reasons) {
    }

    public static final String DISCLAIMER =
            "This is an informational interpretation of wording, not legal advice, and it is not authoritative.";
}
