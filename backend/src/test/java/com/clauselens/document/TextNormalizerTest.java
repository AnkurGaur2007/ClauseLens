package com.clauselens.document;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextNormalizerTest {

    @Test
    void collapsesRunsOfSpacesAndTabsButKeepsParagraphs() {
        String raw = "1.  The   Tenant\t shall pay rent.\r\n\r\n\r\n2. The Landlord may inspect.   ";

        String normalized = TextNormalizer.normalize(raw);

        assertThat(normalized).isEqualTo("""
                1. The Tenant shall pay rent.

                2. The Landlord may inspect.""");
        assertThat(normalized).contains("\n\n");
    }

    @Test
    void removesZeroWidthCharactersAndNormalisesSpaces() {
        String raw = "rent\u00A0is\u200B due\u00AD on the first.";

        String normalized = TextNormalizer.normalize(raw);

        assertThat(normalized).isEqualTo("rent is due on the first.");
    }

    @Test
    void keepsSingleLineBreaksInsideAParagraph() {
        String raw = "Clause 1\nfirst line\nsecond line\n\nClause 2";

        String normalized = TextNormalizer.normalize(raw);

        assertThat(normalized).isEqualTo("Clause 1\nfirst line\nsecond line\n\nClause 2");
    }

    @Test
    void countsWordsAcrossWhitespace() {
        assertThat(TextNormalizer.wordCount("  one\ntwo\tthree  ")).isEqualTo(3);
        assertThat(TextNormalizer.wordCount("")).isZero();
    }

    @Test
    void stripsLeadingAndTrailingWhitespace() {
        assertThat(TextNormalizer.normalize("\n\n  hello  \n\n")).isEqualTo("hello");
    }
}
