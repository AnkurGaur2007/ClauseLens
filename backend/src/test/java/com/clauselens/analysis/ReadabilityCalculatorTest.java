package com.clauselens.analysis;

import com.clauselens.nlp.HeuristicSentenceSplitter;
import com.clauselens.nlp.RegexTokenizer;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ReadabilityCalculatorTest {

    private final ReadabilityCalculator calculator =
            new ReadabilityCalculator(new HeuristicSentenceSplitter(), new RegexTokenizer());

    @Test
    void calculatesBothFormulasOnAHandCountedSentence() {
        // "The cat sat on the mat." => 6 words, 1 sentence, 6 syllables (all one-syllable words).
        // FRE  = 206.835 - 1.015 * (6 / 1) - 84.6 * (6 / 6) = 206.835 - 6.09 - 84.6 = 116.145 -> 116.15
        // FKGL = 0.39 * (6 / 1) + 11.8 * (6 / 6) - 15.59 = 2.34 + 11.8 - 15.59 = -1.45
        ReadabilityResult result = calculator.calculate("The cat sat on the mat.");

        assertThat(result.wordCount()).isEqualTo(6);
        assertThat(result.sentenceCount()).isEqualTo(1);
        assertThat(result.syllableCount()).isEqualTo(6);
        assertThat(result.fleschReadingEase()).isEqualTo(116.15);
        assertThat(result.fleschKincaidGrade()).isEqualTo(-1.45);
        assertThat(result.unavailableReason()).isNull();
    }

    @Test
    void scoresTheWholeDocumentRatherThanAveragingClauses() {
        ReadabilityResult result = calculator.calculate(
                "The tenant pays rent. The landlord maintains the property.");

        assertThat(result.sentenceCount()).isEqualTo(2);
        assertThat(result.wordCount()).isEqualTo(9);
        assertThat(result.syllableCount()).isEqualTo(14);
        assertThat(result.fleschReadingEase()).isNotNull();
        assertThat(result.fleschKincaidGrade()).isNotNull();
    }

    @Test
    void returnsNullScoresAndAReasonInsteadOfNaN() {
        ReadabilityResult blank = calculator.calculate("   ");
        assertThat(blank.fleschReadingEase()).isNull();
        assertThat(blank.fleschKincaidGrade()).isNull();
        assertThat(blank.unavailableReason()).isNotBlank();

        ReadabilityResult noWords = calculator.calculate("??? !!!");
        assertThat(noWords.fleschReadingEase()).isNull();
        assertThat(noWords.unavailableReason()).contains("No word-like tokens");
    }

    @Test
    void warnsWhenTheTextDoesNotLookEnglish() {
        ReadabilityResult result = calculator.calculate("Le contrat est regi par les lois du pays.");

        assertThat(result.fleschReadingEase()).isNotNull();
        assertThat(result.warnings()).anyMatch(warning -> warning.contains("may not be English"));
    }
}
