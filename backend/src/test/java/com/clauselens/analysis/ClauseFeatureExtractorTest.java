package com.clauselens.analysis;

import com.clauselens.nlp.HeuristicPosTagger;
import com.clauselens.nlp.HeuristicSentenceSplitter;
import com.clauselens.nlp.RegexTokenizer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ClauseFeatureExtractorTest {

    private final ClauseFeatureExtractor extractor = new ClauseFeatureExtractor(
            new HeuristicSentenceSplitter(), new RegexTokenizer(), new HeuristicPosTagger(),
            new CommonWordList(), new PhraseLexicon());

    @Test
    void countsSentenceAndWordStatistics() {
        // 17 words, one sentence: The landlord shall maintain the premises in a reasonable condition,
        // and the tenant must pay rent promptly.
        String text = "The landlord shall maintain the premises in a reasonable condition, "
                + "and the tenant must pay rent promptly.";

        ClauseFeatures features = extractor.extract(text, List.of());

        assertThat(features.sentenceCount()).isEqualTo(1);
        assertThat(features.wordCount()).isEqualTo(17);
        assertThat(features.averageSentenceLength()).isEqualTo(17.0);
        assertThat(features.maxSentenceLength()).isEqualTo(17);
        assertThat(features.longSentenceCount()).isZero();
        // premises (3 syllables), reasonable (4), condition (3) => 3/17 = 0.176.
        assertThat(features.longWordRatio()).isEqualTo(0.176);
        // One conjunction ("and") / 17 words = 0.059.
        assertThat(features.conjunctionDensity()).isEqualTo(0.059);
        assertThat(features.nlpBackend()).isEqualTo("heuristic");
    }

    @Test
    void reportsVagueQualifiersWithOffsets() {
        String text = "The landlord shall act in a reasonable manner and respond promptly.";

        ClauseFeatures features = extractor.extract(text, List.of());

        assertThat(features.vagueQualifiers()).extracting(FeatureHit::text)
                .containsExactly("reasonable", "promptly");
        for (FeatureHit hit : features.vagueQualifiers()) {
            assertThat(text.substring(hit.startOffset(), hit.endOffset())).isEqualTo(hit.text());
        }
    }

    @Test
    void countsCrossReferencesWithTheirText() {
        String text = "Subject to clause 4.2 and Section 5, Schedule A and paragraph (b), the terms apply.";

        ClauseFeatures features = extractor.extract(text, List.of());

        assertThat(features.crossReferenceCount()).isEqualTo(4);
        assertThat(features.crossReferences()).extracting(FeatureHit::text)
                .containsExactly("clause 4.2", "Section 5", "Schedule A", "paragraph (b)");
    }

    @Test
    void detectsPassiveConstructions() {
        // Two passives: "must be maintained" and "is paid".
        String text = "The premises must be maintained by the tenant and the rent is paid monthly.";

        ClauseFeatures features = extractor.extract(text, List.of());

        assertThat(features.passiveVoiceCount()).isEqualTo(2);
    }

    @Test
    void flagsSentenceInitialPronounsWithoutAPreviousNounPhrase() {
        ClauseFeatures unclear = extractor.extract("Do it. It must be done.", List.of());
        ClauseFeatures clear = extractor.extract("The tenant pays. It is due.", List.of());

        assertThat(unclear.unclearPronounCount()).isEqualTo(1);
        assertThat(clear.unclearPronounCount()).isZero();
    }

    @Test
    void countsMultipleConditionsPerSentence() {
        ClauseFeatures features = extractor.extract(
                "If the tenant defaults, the landlord may terminate unless the tenant pays, "
                        + "provided that notice is given.", List.of());

        assertThat(features.multipleConditionSentences()).isEqualTo(1);
        assertThat(features.subordinateMarkerCount()).isGreaterThanOrEqualTo(3);
    }

    @Test
    void countsLegalTermsAndTheirDensity() {
        String text = "The indemnification obligation survives termination.";

        ClauseFeatures features = extractor.extract(text, List.of(
                new LegalTermMatcher.Entry("indemnification", List.of(), "Liability"),
                new LegalTermMatcher.Entry("termination", List.of(), "Termination")));

        assertThat(features.legalTermCount()).isEqualTo(2);
        // 5 words, 2 legal terms => 2/5 * 100 = 40.0 per 100 words.
        assertThat(features.legalTermDensity()).isEqualTo(40.0);
        assertThat(features.legalTerms()).extracting(FeatureHit::text)
                .containsExactly("indemnification", "termination");
    }

    @Test
    void isDeterministicForTheSameInput() {
        String text = "If the Customer breaches clause 4.2, the Supplier may terminate for cause.";

        assertThat(extractor.extract(text, List.of())).isEqualTo(extractor.extract(text, List.of()));
    }
}
