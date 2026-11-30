package com.clauselens.document;

import com.clauselens.entity.Clause;
import com.clauselens.entity.Document;
import com.clauselens.entity.DocumentText;
import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import com.clauselens.repository.ClauseRepository;
import com.clauselens.repository.DocumentPageRepository;
import com.clauselens.repository.DocumentRepository;
import com.clauselens.repository.DocumentTextRepository;
import com.clauselens.service.AnalysisCleanup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Splits the stored text into clauses and replaces the document's clause rows atomically. Re-running
 * segmentation (for example after a retry) therefore never leaves duplicate or stale clauses.
 */
@Component
@Order(200)
public class SegmentationStage implements DocumentProcessingStage {

    private static final Logger log = LoggerFactory.getLogger(SegmentationStage.class);

    private final DocumentRepository documents;
    private final DocumentTextRepository documentTexts;
    private final DocumentPageRepository documentPages;
    private final ClauseRepository clauses;
    private final AnalysisCleanup analysisCleanup;
    private final ClauseSegmenter segmenter;

    public SegmentationStage(DocumentRepository documents, DocumentTextRepository documentTexts,
                             DocumentPageRepository documentPages, ClauseRepository clauses,
                             AnalysisCleanup analysisCleanup, ClauseSegmenter segmenter) {
        this.documents = documents;
        this.documentTexts = documentTexts;
        this.documentPages = documentPages;
        this.clauses = clauses;
        this.analysisCleanup = analysisCleanup;
        this.segmenter = segmenter;
    }

    @Override
    public String name() {
        return "segmentation";
    }

    @Override
    public PipelineStageType type() {
        return PipelineStageType.SEGMENT;
    }

    @Override
    @Transactional
    public void process(UUID documentId) {
        Document document = documents.findById(documentId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Document not found."));
        DocumentText text = documentTexts.findByDocumentId(documentId)
                .orElseThrow(() -> new ApiException(ErrorCode.NO_EXTRACTABLE_TEXT,
                        "There is no extracted text to segment. Retry the document."));
        List<PageRange> pages = documentPages.findByDocumentIdOrderByPageNumberAsc(documentId).stream()
                .map(page -> new PageRange(page.getPageNumber(), page.getStartOffset(), page.getEndOffset()))
                .toList();

        // Re-segmentation replaces clauses, so any previous analysis of them must go first.
        analysisCleanup.deleteForDocument(documentId);
        // Break parent links first, then delete: a self-referencing bulk delete is not safe with
        // immediate foreign keys because the parent row can be removed before its child.
        clauses.clearParentsByDocumentId(documentId);
        clauses.deleteByDocumentId(documentId);
        // Flush the delete before inserting so re-runs never reference rows removed in this transaction.
        clauses.flush();
        List<ClauseSegmenter.SegmentedClause> segmented = segmenter.segment(text.getContent(), pages);
        Map<Integer, Clause> saved = new HashMap<>();
        for (ClauseSegmenter.SegmentedClause unit : segmented) {
            Clause parent = unit.parentIndex() == null ? null : saved.get(unit.parentIndex());
            Clause clause = new Clause(document, parent, unit.clauseNumber(), unit.heading(),
                    unit.pageNumber(), unit.text(), unit.index(), unit.startOffset(), unit.endOffset(),
                    unit.clauseType(), unit.depth(), unit.flags());
            clauses.saveAndFlush(clause);
            saved.put(unit.index(), clause);
        }
        log.info("Segmented documentId={} clauses={}", documentId, segmented.size());
    }
}
