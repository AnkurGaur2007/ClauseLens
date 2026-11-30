package com.clauselens.explanation;

import com.clauselens.analysis.ClauseScore;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RuleBasedExplanationProviderTest {

    private final RuleBasedExplanationProvider provider = new RuleBasedExplanationProvider();

    @Test
    void replacesArchaicWordsWithoutChangingNumbers() {
        ExplanationResult result = provider.explain(context(
                "Notwithstanding clause 4, the Tenant shall pay £500 within 30 days."));

        assertThat(result.simplifiedText()).isNotNull();
        assertThat(result.simplifiedText()).contains("Despite").contains("£500").contains("30 days");
        assertThat(result.preservationCheck().passed()).isTrue();
        assertThat(result.generatedBy()).isEqualTo("rule-based-v1");
        assertThat(result.disclaimer()).contains("not legal advice");
    }

    @Test
    void splitsAtSemicolonsButKeepsEveryCondition() {
        ExplanationResult result = provider.explain(context(
                "The Tenant shall pay rent; the Landlord shall repair the roof if notice is given."));

        assertThat(result.simplifiedText()).contains(". The Landlord").contains("if notice is given");
        assertThat(result.preservationCheck().passed()).isTrue();
    }

    @Test
    void leavesUnsafePassiveRewritesAloneAndSaysSo() {
        ExplanationResult result = provider.explain(context(
                "The premises must be maintained by the Tenant."));

        assertThat(result.simplifiedText()).isNull();
        assertThat(result.preservationCheck().passed()).isTrue();
        assertThat(result.preservationCheck().reasons()).anyMatch(reason -> reason.contains("No safe simplification"));
    }

    @Test
    void fallsBackToWhyHardWhenTheSimplificationFailsTheCheck() {
        ExplanationResult result = provider.explain(context(
                "The Tenant shall pay 30 days before the start."));

        assertThat(result.whyHard()).isNotBlank();
        assertThat(result.keyTerms()).isNotEmpty();
        assertThat(result.disclaimer()).contains("not legal advice");
    }

    private ExplanationContext context(String text) {
        ClauseScore score = new ClauseScore(40.0, "MODERATE", false, null, Map.of("sentenceLength", 20.0),
                List.of(new ClauseScore.ScoreComponent("sentenceLength", Map.of("value", 20.0),
                        20.0, 0.2, 4.0, "Average sentence length is 20.0 words.")),
                List.of(new ClauseScore.ClauseWarning("LONG_SENTENCE",
                        "A sentence may be hard to follow.", null, null)));
        return new ExplanationContext(text, null, score, null,
                List.of(new ExplanationContext.DetectedTermView("indemnify", "LIABILITY",
                        "To cover someone else's loss.", 0, 9)));
    }
}
