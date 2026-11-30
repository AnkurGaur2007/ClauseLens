package com.clauselens.document;

import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import com.clauselens.support.SampleDocuments;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FileTypeDetectorTest {

    private final FileTypeDetector detector = new FileTypeDetector();

    @TempDir
    Path tempDir;

    @Test
    void detectsPdfFromContent() throws Exception {
        Path file = Files.write(tempDir.resolve("agreement"), SampleDocuments.pdf("TENANCY AGREEMENT"));

        DetectedDocumentType detected = detector.detect(file);

        assertThat(detected.supported()).isTrue();
        assertThat(detected.supportedType()).isEqualTo(SupportedFileType.PDF);
        assertThat(detected.mediaType()).isEqualTo("application/pdf");
    }

    @Test
    void detectsDocxFromContent() throws Exception {
        Path file = Files.write(tempDir.resolve("contract"), SampleDocuments.docx("EMPLOYMENT AGREEMENT"));

        DetectedDocumentType detected = detector.detect(file);

        assertThat(detected.supported()).isTrue();
        assertThat(detected.supportedType()).isEqualTo(SupportedFileType.DOCX);
    }

    @Test
    void rejectsExecutableRenamedAsPdf() throws Exception {
        // The extension is irrelevant: detection reads the bytes, not the name.
        Path renamed = Files.write(tempDir.resolve("rental-agreement.pdf"), SampleDocuments.fakeExecutable());

        DetectedDocumentType detected = detector.detect(renamed);

        assertThat(detected.supported()).isFalse();
        assertThat(detector.friendlyLabel(detected.mediaType())).isEqualTo("a Windows executable");
    }

    @Test
    void rejectsPlainTextRenamedAsDocx() throws Exception {
        Path renamed = Files.write(tempDir.resolve("notes.docx"), SampleDocuments.plainText("just some notes"));

        DetectedDocumentType detected = detector.detect(renamed);

        assertThat(detected.supported()).isFalse();
    }

    @Test
    void encryptedPdfIsStillDetectedAsPdfAndRejectedByValidation() throws Exception {
        // Encryption is not a magic-byte property, so detection still says PDF; the PDF pre-flight
        // check is what surfaces the friendly ENCRYPTED_DOCUMENT error.
        Path encrypted = Files.write(tempDir.resolve("protected.pdf"), SampleDocuments.encryptedPdf());

        DetectedDocumentType detected = detector.detect(encrypted);
        assertThat(detected.supportedType()).isEqualTo(SupportedFileType.PDF);

        PdfTextExtractor extractor = new PdfTextExtractor(
                com.clauselens.support.TestProperties.defaults(tempDir));
        assertThatThrownBy(() -> extractor.validate(encrypted))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).code())
                        .isEqualTo(ErrorCode.ENCRYPTED_DOCUMENT));
    }
}
