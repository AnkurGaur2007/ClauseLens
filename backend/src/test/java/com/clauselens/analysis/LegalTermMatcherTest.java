package com.clauselens.analysis;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LegalTermMatcherTest {

    private static final List<LegalTermMatcher.Entry> ENTRIES = List.of(
            new LegalTermMatcher.Entry("force majeure", List.of(), "Other"),
            new LegalTermMatcher.Entry("force", List.of(), "Obligation"),
            new LegalTermMatcher.Entry("termination", List.of("terminate"), "Termination"),
            new LegalTermMatcher.Entry("indemnification", List.of("indemnify"), "Liability"),
            new LegalTermMatcher.Entry("breach", List.of("breach of contract"), "Obligation"));

    @Test
    void findsEachOccurrenceOnceWithExactOffsets() {
        String text = "The Force Majeure event excuses performance. A force majeure clause prevails "
                + "over force of law. The Termination Date is defined, and termination follows. "
                + "Indemnification duties and indemnify obligations. "
                + "Breach of contract differs from a breach.";

        List<LegalTermMatcher.TermHit> hits = LegalTermMatcher.find(text, ENTRIES);

        assertThat(hits).hasSize(9);
        for (LegalTermMatcher.TermHit hit : hits) {
            assertThat(text.substring(hit.startOffset(), hit.endOffset())).isEqualTo(hit.matchedText());
        }
        assertThat(hits).extracting(LegalTermMatcher.TermHit::matchedText).containsExactly(
                "Force Majeure", "force majeure", "force", "Termination",
                "termination", "Indemnification", "indemnify", "Breach of contract", "breach");
    }

    @Test
    void aCapitalisedTermAfterTheIsADefinedTermNotJargon() {
        String text = "The Termination Date is defined. Any termination must be written.";

        List<LegalTermMatcher.TermHit> hits = LegalTermMatcher.find(text, ENTRIES);

        assertThat(hits).hasSize(2);
        assertThat(hits.get(0).kind()).isEqualTo("DEFINED_TERM");
        assertThat(hits.get(0).matchedText()).isEqualTo("Termination");
        assertThat(hits.get(1).kind()).isEqualTo("JARGON");
        assertThat(hits.get(1).matchedText()).isEqualTo("termination");
    }

    @Test
    void longestMatchWinsAndPluralsAreFound() {
        String text = "Force majeure applies. The terminations were lawful.";

        List<LegalTermMatcher.TermHit> hits = LegalTermMatcher.find(text, ENTRIES);

        assertThat(hits).extracting(LegalTermMatcher.TermHit::matchedText)
                .containsExactly("Force majeure", "terminations");
        assertThat(hits.get(0).term()).isEqualTo("force majeure");
        assertThat(hits.get(1).term()).isEqualTo("termination");
    }

    @Test
    void doesNotMatchInsideWords() {
        List<LegalTermMatcher.TermHit> hits = LegalTermMatcher.find("Reinforcement and enforcing.", ENTRIES);

        assertThat(hits).isEmpty();
    }
}
