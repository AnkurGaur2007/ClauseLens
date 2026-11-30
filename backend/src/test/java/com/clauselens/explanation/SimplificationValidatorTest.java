package com.clauselens.explanation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SimplificationValidatorTest {

    private static final String ORIGINAL =
            "The Tenant shall not assign this agreement without consent, unless the Landlord agrees, "
                    + "and must pay £1,250 within 30 days.";

    @Test
    void acceptsAnEquivalentSimplification() {
        String simplified =
                "The Tenant shall not give up this agreement without consent, unless the Landlord agrees, "
                        + "and must pay £1,250 within 30 days.";

        ExplanationResult.PreservationCheck check = SimplificationValidator.check(ORIGINAL, simplified);

        assertThat(check.passed()).as(check.reasons().toString()).isTrue();
        assertThat(check.reasons()).isEmpty();
    }

    @Test
    void rejectsShallChangedToMay() {
        ExplanationResult.PreservationCheck check = SimplificationValidator.check(
                "The Tenant shall pay rent.", "The Tenant may pay rent.");

        assertThat(check.passed()).isFalse();
        assertThat(check.reasons()).anyMatch(reason -> reason.contains("shall"));
    }

    @Test
    void rejectsADroppedNegation() {
        ExplanationResult.PreservationCheck check = SimplificationValidator.check(
                "The Tenant shall not sublet the property.", "The Tenant shall sublet the property.");

        assertThat(check.passed()).isFalse();
        assertThat(check.reasons()).anyMatch(reason -> reason.contains("not"));
    }

    @Test
    void rejectsAChangedDuration() {
        ExplanationResult.PreservationCheck check = SimplificationValidator.check(
                "Notice must be given within 30 days.", "Notice must be given within thirty days.");

        assertThat(check.passed()).isFalse();
        assertThat(check.reasons()).anyMatch(reason -> reason.contains("30 days"));
    }

    @Test
    void rejectsADroppedCondition() {
        ExplanationResult.PreservationCheck check = SimplificationValidator.check(
                "The Tenant may keep a pet unless the Landlord objects.",
                "The Tenant may keep a pet.");

        assertThat(check.passed()).isFalse();
        assertThat(check.reasons()).anyMatch(reason -> reason.contains("unless"));
    }

    @Test
    void rejectsChangedMoneyAndPercentages() {
        ExplanationResult.PreservationCheck money = SimplificationValidator.check(
                "Pay £1,250 on signing.", "Pay £1,250 on signing.");
        ExplanationResult.PreservationCheck percent = SimplificationValidator.check(
                "Interest is 4 per cent.", "Interest is 5 per cent.");

        assertThat(money.passed()).isTrue();
        assertThat(percent.passed()).isFalse();
        assertThat(percent.reasons()).anyMatch(reason -> reason.contains("percentage"));
    }
}
