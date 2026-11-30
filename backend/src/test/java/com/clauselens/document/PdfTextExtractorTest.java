package com.clauselens.document;

import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import com.clauselens.support.SampleDocuments;
import com.clauselens.support.TestProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PdfTextExtractorTest {

    @TempDir
    Path tempDir;

    @Test
    void extractsPerPageAndRecordsPageOffsets() throws Exception {
        PdfTextExtractor extractor = new PdfTextExtractor(TestProperties.defaults(tempDir));
        Path pdf = Files.write(tempDir.resolve("agreement.pdf"), SampleDocuments.pdf(
                "TENANCY AGREEMENT\n\nThe Tenant shall pay the rent.",
                "INSPECTION\n\nThe Landlord may inspect with 24 hours notice."));

        ExtractedText extracted = extractor.extract(pdf);

        assertThat(extracted.pageCount()).isEqualTo(2);
        assertThat(extracted.pages()).hasSize(2);
        assertThat(extracted.text()).contains("TENANCY AGREEMENT").contains("24 hours notice");
        PageRange first = extracted.pages().get(0);
        PageRange second = extracted.pages().get(1);
        assertThat(first.pageNumber()).isEqualTo(1);
        assertThat(extracted.text().substring(first.startOffset(), first.endOffset()))
                .contains("TENANCY AGREEMENT");
        assertThat(second.pageNumber()).isEqualTo(2);
        assertThat(second.startOffset()).isGreaterThan(first.endOffset());
        assertThat(extracted.text().substring(second.startOffset(), second.endOffset()))
                .contains("INSPECTION");
    }

    @Test
    void rejectsPdfAbovePageLimit() throws Exception {
        PdfTextExtractor extractor = new PdfTextExtractor(
                TestProperties.build(tempDir, 1_000_000, 1, 1_000_000, 100));
        Path pdf = Files.write(tempDir.resolve("two-pages.pdf"), SampleDocuments.pdf("one", "two"));

        assertThatThrownBy(() -> extractor.extract(pdf))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).code())
                        .isEqualTo(ErrorCode.TOO_MANY_PAGES));
    }

    @Test
    void blankPagesProduceNoText() throws Exception {
        PdfTextExtractor extractor = new PdfTextExtractor(TestProperties.defaults(tempDir));
        Path pdf = Files.write(tempDir.resolve("scanned.pdf"), SampleDocuments.blankPdf());

        ExtractedText extracted = extractor.extract(pdf);

        assertThat(extracted.text()).isBlank();
    }
}
