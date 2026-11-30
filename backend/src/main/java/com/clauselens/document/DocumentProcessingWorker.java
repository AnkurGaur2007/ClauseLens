package com.clauselens.document;

import com.clauselens.entity.Document;
import com.clauselens.entity.ProcessingStatus;
import com.clauselens.repository.DocumentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/** Small transactional unit used by the pipeline to move a document between states. */
@Service
public class DocumentProcessingWorker {

    private static final int MAX_REASON_LENGTH = 1_000;

    private final DocumentRepository documents;

    public DocumentProcessingWorker(DocumentRepository documents) {
        this.documents = documents;
    }

    @Transactional
    public void markStatus(UUID documentId, ProcessingStatus status) {
        documents.findById(documentId).ifPresent(document -> {
            document.setProcessingStatus(status);
            document.setFailureReason(null);
            document.setCompletedAt(null);
        });
    }

    /** Marks the resting state of the last enabled stage. */
    @Transactional
    public void markSettled(UUID documentId, ProcessingStatus status) {
        documents.findById(documentId).ifPresent(document -> {
            if (document.getProcessingStatus() == ProcessingStatus.FAILED) {
                return;
            }
            document.setProcessingStatus(status);
            document.setCompletedAt(Instant.now());
            document.setFailureReason(null);
        });
    }

    @Transactional
    public void markFailed(UUID documentId, String reason) {
        documents.findById(documentId).ifPresent(document -> {
            document.setProcessingStatus(ProcessingStatus.FAILED);
            document.setCompletedAt(null);
            document.setFailureReason(truncate(reason));
        });
    }

    private String truncate(String reason) {
        String value = reason == null || reason.isBlank()
                ? "Processing failed. Please try again."
                : reason.strip();
        return value.length() <= MAX_REASON_LENGTH ? value : value.substring(0, MAX_REASON_LENGTH);
    }
}
