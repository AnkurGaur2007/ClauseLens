package com.clauselens.nlp;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HeuristicNlpTest {

    private final HeuristicSentenceSplitter splitter = new HeuristicSentenceSplitter();

    @Test
    void doesNotSplitOnLegalAbbreviations() {
        List<String> sentences = splitter.split(
                "The Supplier is Acme Inc. and the Customer is Beta Ltd. No. 5 applies. "
                        + "This clause survives.");

        assertThat(sentences).hasSize(2);
        assertThat(sentences.get(0)).contains("Acme Inc.").contains("Beta Ltd.").contains("No. 5 applies.");
    }

    @Test
    void keepsDecimalNumbersInsideSentences() {
        List<String> sentences = splitter.split("Clause 4.2 applies. It overrides clause 9.1.");

        assertThat(sentences).containsExactly("Clause 4.2 applies.", "It overrides clause 9.1.");
    }

    @Test
    void tokenizerKeepsApostrophesAndHyphens() {
        List<String> tokens = new RegexTokenizer().tokenize("The supplier's non-exclusive licence (2026).");

        assertThat(tokens).containsExactly("The", "supplier's", "non-exclusive", "licence", "2026");
    }

    @Test
    void taggerMarksBePlusParticipleAsPassivePattern() {
        List<TaggedToken> tagged = new HeuristicPosTagger().tag(
                new RegexTokenizer().tokenize("The rent is paid monthly."));

        assertThat(tagged).extracting(TaggedToken::tag).containsExactly("DT", "NN", "VBZ", "VBN", "NN");
    }
}
