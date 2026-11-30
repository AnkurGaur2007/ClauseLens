package com.clauselens.document;

import com.clauselens.entity.Document;
import com.clauselens.entity.ProcessingStatus;
import com.clauselens.repository.DocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * A queued or running document cannot survive an API restart: the in-memory pipeline task is gone.
 * On startup such documents are marked FAILED with a retry instruction rather than being left to
 * poll forever. See docs/DECISIONS.md.
 */
@Component
public class DocumentRecoveryService {

    private static final Logger log = LoggerFactory.getLogger(DocumentRecoveryService.class);

    static final String INTERRUPTED_REASON =
            "Processing was interrupted by a restart. Retry the document to run it again.";

    private static final List<ProcessingStatus> IN_PROGRESS = List.of(
            ProcessingStatus.UPLOADED,
            ProcessingStatus.EXTRACTING,
            ProcessingStatus.SEGMENTING,
            ProcessingStatus.ANALYZING);

    private final DocumentRepository documents;

    public DocumentRecoveryService(DocumentRepository documents) {
        this.documents = documents;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void recoverInterruptedDocuments() {
        List<Document> stuck = documents.findByProcessingStatusIn(IN_PROGRESS);
        for (Document document : stuck) {
            document.setProcessingStatus(ProcessingStatus.FAILED);
            document.setFailureReason(INTERRUPTED_REASON);
            document.setCompletedAt(null);
        }
        if (!stuck.isEmpty()) {
            log.warn("Marked {} document(s) FAILED after a restart", stuck.size());
        }
    }
}
