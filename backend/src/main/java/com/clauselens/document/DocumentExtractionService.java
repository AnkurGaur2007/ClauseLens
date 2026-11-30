package com.clauselens.document;

import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import org.springframework.stereotype.Service;

import java.nio.file.Path;

@Service
public class DocumentExtractionService {

    private final PdfTextExtractor pdfTextExtractor;
    private final DocxTextExtractor docxTextExtractor;
    private final ZipBombGuard zipBombGuard;

    public DocumentExtractionService(PdfTextExtractor pdfTextExtractor,
                                     DocxTextExtractor docxTextExtractor,
                                     ZipBombGuard zipBombGuard) {
        this.pdfTextExtractor = pdfTextExtractor;
        this.docxTextExtractor = docxTextExtractor;
        this.zipBombGuard = zipBombGuard;
    }

    /**
     * Cheap pre-flight validation at upload time: encryption, PDF page limit, and DOCX archive
     * expansion. Returns the PDF page count (null for DOCX, which has no reliable page count).
     */
    public Integer validateForUpload(Path path, SupportedFileType type) {
        return switch (type) {
            case PDF -> pdfTextExtractor.validate(path);
            case DOCX -> {
                zipBombGuard.validate(path);
                yield null;
            }
        };
    }

    public ExtractedText extract(Path path, SupportedFileType type) {
        ExtractedText extracted = switch (type) {
            case PDF -> pdfTextExtractor.extract(path);
            case DOCX -> docxTextExtractor.extract(path);
        };
        if (extracted.text().isBlank()) {
            throw new ApiException(ErrorCode.NO_EXTRACTABLE_TEXT,
                    "No extractable text was found in this document. If it is a scanned PDF, OCR is not supported yet.");
        }
        return extracted;
    }
}
