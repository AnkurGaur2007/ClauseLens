package com.clauselens.document;

import com.clauselens.entity.Document;
import com.clauselens.entity.DocumentPage;
import com.clauselens.entity.DocumentSourceType;
import com.clauselens.entity.DocumentText;
import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import com.clauselens.repository.DocumentPageRepository;
import com.clauselens.repository.DocumentRepository;
import com.clauselens.repository.DocumentTextRepository;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Extracts normalised text, persists it with the page-to-text offset map, and records the page
 * count. Later stages read the persisted text instead of the original file.
 */
@Component
@Order(100)
public class ExtractionStage implements DocumentProcessingStage {

    private final DocumentRepository documents;
    private final DocumentTextRepository documentTexts;
    private final DocumentPageRepository documentPages;
    private final StoredFileService storage;
    private final DocumentExtractionService extractionService;

    public ExtractionStage(DocumentRepository documents, DocumentTextRepository documentTexts,
                           DocumentPageRepository documentPages, StoredFileService storage,
                           DocumentExtractionService extractionService) {
        this.documents = documents;
        this.documentTexts = documentTexts;
        this.documentPages = documentPages;
        this.storage = storage;
        this.extractionService = extractionService;
    }

    @Override
    public String name() {
        return "extraction";
    }

    @Override
    public PipelineStageType type() {
        return PipelineStageType.EXTRACT;
    }

    @Override
    @Transactional
    public void process(UUID documentId) {
        Document document = documents.findById(documentId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Document not found."));

        if (document.getSourceType() == DocumentSourceType.PASTED) {
            if (documentTexts.findByDocumentId(documentId).isEmpty()) {
                throw new ApiException(ErrorCode.NO_EXTRACTABLE_TEXT,
                        "The pasted text could not be found. Please submit it again.");
            }
            return;
        }

        if (document.getStoragePath() == null) {
            throw new ApiException(ErrorCode.CORRUPT_DOCUMENT,
                    "The uploaded file is no longer available. Please upload it again.");
        }
        Path file = storage.resolve(document.getStoragePath());
        if (!Files.isRegularFile(file)) {
            throw new ApiException(ErrorCode.CORRUPT_DOCUMENT,
                    "The uploaded file is no longer available. Please upload it again.");
        }

        SupportedFileType type = SupportedFileType.fromContentType(document.getContentType())
                .orElseThrow(() -> new ApiException(ErrorCode.UNSUPPORTED_FILE_TYPE,
                        "This document type is not supported."));
        ExtractedText extracted = extractionService.extract(file, type);
        int wordCount = TextNormalizer.wordCount(extracted.text());

        DocumentText text = documentTexts.findByDocumentId(documentId).orElse(null);
        if (text == null) {
            documentTexts.save(new DocumentText(documentId, extracted.text(),
                    extracted.text().length(), wordCount, extracted.method()));
        } else {
            text.update(extracted.text(), extracted.text().length(), wordCount, extracted.method());
        }

        documentPages.deleteByDocumentId(documentId);
        for (PageRange range : extracted.pages()) {
            documentPages.save(new DocumentPage(document, range.pageNumber(),
                    range.startOffset(), range.endOffset()));
        }
        if (extracted.pageCount() > 0) {
            document.setPageCount(extracted.pageCount());
        }
    }
}
