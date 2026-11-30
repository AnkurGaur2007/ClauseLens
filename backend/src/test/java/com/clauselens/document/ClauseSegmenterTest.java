package com.clauselens.document;

import com.clauselens.entity.ClauseType;
import com.clauselens.nlp.HeuristicSentenceSplitter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class ClauseSegmenterTest {

    private final ClauseSegmenter segmenter = new ClauseSegmenter(new HeuristicSentenceSplitter());

    @ParameterizedTest
    @ValueSource(strings = {
            "rental-agreement.txt", "employment-contract.txt",
            "software-terms.txt", "plain-language-control.txt"})
    void sampleCorpusSatisfiesTheNoTextLostInvariant(String sample) throws IOException {
        String text = TextNormalizer.normalize(Files.readString(samplePath(sample)));
        List<ClauseSegmenter.SegmentedClause> clauses = segmenter.segment(text, List.of());

        assertThat(clauses).hasSizeGreaterThan(3);
        for (ClauseSegmenter.SegmentedClause clause : clauses) {
            assertThat(clause.text()).isEqualTo(text.substring(clause.startOffset(), clause.endOffset()));
        }
        for (int i = 1; i < clauses.size(); i++) {
            assertThat(clauses.get(i).startOffset()).isGreaterThanOrEqualTo(clauses.get(i - 1).endOffset());
        }
        String joined = clauses.stream().map(ClauseSegmenter.SegmentedClause::text).reduce("", String::concat);
        assertThat(withoutWhitespace(joined)).isEqualTo(withoutWhitespace(text));
    }

    @Test
    void rentalSampleBuildsTheNumberedHierarchy() throws IOException {
        String text = TextNormalizer.normalize(Files.readString(samplePath("rental-agreement.txt")));
        List<ClauseSegmenter.SegmentedClause> clauses = segmenter.segment(text, List.of());

        assertThat(clauses).hasSize(26);
        ClauseSegmenter.SegmentedClause oneTwo = byNumber(clauses, "1.2");
        ClauseSegmenter.SegmentedClause letterA = byNumber(clauses, "(a)");
        ClauseSegmenter.SegmentedClause romanI = byNumber(clauses, "(i)");

        assertThat(oneTwo.depth()).isEqualTo(2);
        assertThat(clauses.get(oneTwo.parentIndex()).clauseNumber()).isEqualTo("1");
        assertThat(letterA.depth()).isEqualTo(3);
        assertThat(clauses.get(letterA.parentIndex()).clauseNumber()).isEqualTo("1.2");
        assertThat(romanI.depth()).isEqualTo(4);
        assertThat(clauses.get(romanI.parentIndex()).clauseNumber()).isEqualTo("(a)");
        assertThat(clauses).anyMatch(clause -> clause.clauseType() == ClauseType.HEADING);
        assertThat(clauses).anyMatch(clause -> clause.clauseType() == ClauseType.NUMBERED);
    }

    @Test
    void employmentSampleUsesArticleHeadingsAndNestedClauses() throws IOException {
        String text = TextNormalizer.normalize(Files.readString(samplePath("employment-contract.txt")));
        List<ClauseSegmenter.SegmentedClause> clauses = segmenter.segment(text, List.of());

        assertThat(clauses).hasSize(32);
        assertThat(clauses).anyMatch(clause -> "ARTICLE 1".equals(clause.clauseNumber()));
        ClauseSegmenter.SegmentedClause two = byNumber(clauses, "1.2");
        assertThat(two.depth()).isEqualTo(2);
        assertThat(clauses.get(two.parentIndex()).clauseType()).isEqualTo(ClauseType.HEADING);
    }

    @Test
    void softwareTermsSampleSegmentsAllSections() throws IOException {
        String text = TextNormalizer.normalize(Files.readString(samplePath("software-terms.txt")));
        List<ClauseSegmenter.SegmentedClause> clauses = segmenter.segment(text, List.of());

        assertThat(clauses).hasSize(38);
        assertThat(clauses).anyMatch(clause -> "SECTION 5".equals(clause.clauseNumber()));
        assertThat(clauses).anyMatch(clause -> "(b)".equals(clause.clauseNumber()));
    }

    @Test
    void plainLanguageSampleFallsBackToParagraphs() throws IOException {
        String text = TextNormalizer.normalize(Files.readString(samplePath("plain-language-control.txt")));
        List<ClauseSegmenter.SegmentedClause> clauses = segmenter.segment(text, List.of());

        assertThat(clauses).hasSize(6);
        assertThat(clauses.stream().filter(clause -> clause.clauseType() == ClauseType.PARAGRAPH).count())
                .isEqualTo(6);
    }

    @Test
    void aNumberInsideASentenceIsNotAClauseStart() {
        String text = "The rate is 1.1 per cent. This is not a clause.";

        List<ClauseSegmenter.SegmentedClause> clauses = segmenter.segment(text, List.of());

        assertThat(clauses).hasSize(2);
        assertThat(clauses).allMatch(clause -> clause.clauseType() == ClauseType.SENTENCE);
        assertThat(clauses).noneMatch(clause -> "1.1".equals(clause.clauseNumber()));
    }

    @Test
    void numberingThatRestartsBeginsANewRoot() {
        String text = "1. First\n1.1 Child\n2. Second\n1. Restarted";

        List<ClauseSegmenter.SegmentedClause> clauses = segmenter.segment(text, List.of());

        assertThat(clauses).hasSize(4);
        ClauseSegmenter.SegmentedClause restarted = byNumber(clauses, "1", 1);
        assertThat(restarted.parentIndex()).isNull();
        assertThat(restarted.depth()).isEqualTo(1);
    }

    @Test
    void mixedListStylesNestAndWindowsLineEndingsAreHandled() {
        String text = "1. Main\r\n(a) Letter\r\n(i) Roman\r\n2. Next";

        List<ClauseSegmenter.SegmentedClause> clauses = segmenter.segment(text, List.of());

        assertThat(clauses).hasSize(4);
        assertThat(byNumber(clauses, "(a)").depth()).isEqualTo(2);
        assertThat(byNumber(clauses, "(i)").depth()).isEqualTo(3);
        assertThat(byNumber(clauses, "2").parentIndex()).isNull();
    }

    @Test
    void repeatedFootersAreFlaggedNotDeleted() {
        String text = "1. First\nSample footer\n2. Second\nSample footer\n3. Third\nSample footer";

        List<ClauseSegmenter.SegmentedClause> clauses = segmenter.segment(text, List.of());

        List<ClauseSegmenter.SegmentedClause> footers = clauses.stream()
                .filter(clause -> clause.text().equals("Sample footer")).toList();
        assertThat(footers).hasSize(3);
        assertThat(footers).allMatch(clause -> clause.flags().contains("REPEATED_HEADER_FOOTER"));
    }

    @Test
    void veryLongClausesAreFlaggedAndNotSplit() {
        String longText = "1. " + "word ".repeat(90).strip();

        List<ClauseSegmenter.SegmentedClause> clauses = segmenter.segment(longText, List.of());

        assertThat(clauses).hasSize(1);
        assertThat(clauses.get(0).flags()).contains("LONG_CLAUSE");
    }

    @Test
    void unclassifiableTextIsKeptAsUnclassified() {
        String text = "1. Numbered\n??? !!";

        List<ClauseSegmenter.SegmentedClause> clauses = segmenter.segment(text, List.of());

        String joined = clauses.stream().map(ClauseSegmenter.SegmentedClause::text).reduce("", String::concat);
        assertThat(withoutWhitespace(joined)).isEqualTo(withoutWhitespace(text));
    }

    private ClauseSegmenter.SegmentedClause byNumber(List<ClauseSegmenter.SegmentedClause> clauses, String number) {
        return byNumber(clauses, number, 0);
    }

    private ClauseSegmenter.SegmentedClause byNumber(List<ClauseSegmenter.SegmentedClause> clauses,
                                                     String number, int occurrence) {
        return clauses.stream().filter(clause -> number.equals(clause.clauseNumber()))
                .skip(occurrence).findFirst().orElseThrow();
    }

    private static Path samplePath(String name) {
        Path direct = Path.of("..", "samples", name);
        return Files.exists(direct) ? direct : Path.of("samples", name);
    }

    private static String withoutWhitespace(String value) {
        return value.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }
}
