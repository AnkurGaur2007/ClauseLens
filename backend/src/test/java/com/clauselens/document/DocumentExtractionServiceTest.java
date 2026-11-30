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

class DocumentExtractionServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void scannedPdfWithoutTextGivesClearOcrMessage() throws Exception {
        var properties = TestProperties.defaults(tempDir);
        var service = new DocumentExtractionService(
                new PdfTextExtractor(properties),
                new DocxTextExtractor(new ZipBombGuard(properties)),
                new ZipBombGuard(properties));
        Path blank = Files.write(tempDir.resolve("scan.pdf"), SampleDocuments.blankPdf());

        assertThatThrownBy(() -> service.extract(blank, SupportedFileType.PDF))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> {
                    ApiException apiException = (ApiException) exception;
                    assertThat(apiException.code()).isEqualTo(ErrorCode.NO_EXTRACTABLE_TEXT);
                    assertThat(apiException.getMessage()).contains("OCR is not supported yet");
                });
    }
}
