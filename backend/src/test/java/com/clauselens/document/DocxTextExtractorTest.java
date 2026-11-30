package com.clauselens.document;

import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import com.clauselens.support.SampleDocuments;
import com.clauselens.support.TestProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocxTextExtractorTest {

    @TempDir
    Path tempDir;

    private DocxTextExtractor extractor(long maxUncompressed, int ratio) {
        return new DocxTextExtractor(new ZipBombGuard(
                TestProperties.build(tempDir, 1_000_000, 300, maxUncompressed, ratio)));
    }

    @Test
    void keepsParagraphBoundaries() throws Exception {
        Path docx = Files.write(tempDir.resolve("employment.docx"), SampleDocuments.docx(
                "EMPLOYMENT AGREEMENT",
                "1. The Employee shall work 37 hours per week.",
                "2. The Employer may terminate with notice."));

        ExtractedText extracted = extractor(50_000_000, 100).extract(docx);

        assertThat(extracted.text()).contains("EMPLOYMENT AGREEMENT");
        assertThat(extracted.text()).contains("37 hours per week");
        assertThat(extracted.text()).contains("\n");
        assertThat(extracted.text().lines().filter(line -> !line.isBlank()).count()).isGreaterThanOrEqualTo(3);
        assertThat(extracted.method()).isEqualTo("tika-docx");
    }

    @Test
    void rejectsArchivesThatExpandTooFar() throws Exception {
        Path bomb = tempDir.resolve("bomb.docx");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(bomb))) {
            zip.putNextEntry(new ZipEntry("[Content_Types].xml"));
            zip.write("<?xml version=\"1.0\"?><Types/>".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("word/document.xml"));
            zip.write(new byte[5 * 1024 * 1024]); // highly compressible payload
            zip.closeEntry();
        }

        assertThatThrownBy(() -> extractor(50_000_000, 10).extract(bomb))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).code())
                        .isEqualTo(ErrorCode.DOCX_ARCHIVE_REJECTED));
    }

    @Test
    void rejectsArchivesWithTooMuchUncompressedData() throws Exception {
        Path bomb = tempDir.resolve("large.docx");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(bomb))) {
            zip.putNextEntry(new ZipEntry("word/document.xml"));
            zip.write(new byte[64 * 1024]);
            zip.closeEntry();
        }

        assertThatThrownBy(() -> extractor(1024, 10_000).extract(bomb))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).code())
                        .isEqualTo(ErrorCode.DOCX_ARCHIVE_REJECTED));
    }

    @Test
    void rejectsNonZipContent() throws Exception {
        Path notADocx = Files.write(tempDir.resolve("fake.docx"), SampleDocuments.plainText("not a docx"));

        assertThatThrownBy(() -> extractor(50_000_000, 100).extract(notADocx))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).code())
                        .isEqualTo(ErrorCode.CORRUPT_DOCUMENT));
    }

    @Test
    void producesEmptyTextForTextLessArchive() throws Exception {
        // A structurally valid empty DOCX: paragraph list is empty.
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (var document = new org.apache.poi.xwpf.usermodel.XWPFDocument()) {
            document.write(output);
        }
        Path empty = Files.write(tempDir.resolve("empty.docx"), output.toByteArray());

        ExtractedText extracted = extractor(50_000_000, 100).extract(empty);

        assertThat(extracted.text()).isBlank();
    }
}
