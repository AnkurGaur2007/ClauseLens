package com.clauselens.document;

import com.clauselens.config.AsyncConfig;
import com.clauselens.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Runs the enabled stage chain, in order, asynchronously on the bounded executor. A failure marks
 * the document FAILED with a user-facing reason; the client sees it through status polling.
 */
@Component
public class DocumentPipeline {

    private static final Logger log = LoggerFactory.getLogger(DocumentPipeline.class);

    private final TaskExecutor executor;
    private final List<DocumentProcessingStage> stages;
    private final PipelineProperties pipelineProperties;
    private final DocumentProcessingWorker worker;

    public DocumentPipeline(@Qualifier(AsyncConfig.PIPELINE_EXECUTOR) TaskExecutor executor,
                            List<DocumentProcessingStage> stages,
                            PipelineProperties pipelineProperties,
                            DocumentProcessingWorker worker) {
        this.pipelineProperties = pipelineProperties;
        this.stages = stages.stream()
                .filter(stage -> pipelineProperties.enabled(stage.type()))
                .toList();
        if (this.stages.isEmpty()) {
            throw new IllegalStateException(
                    "clauselens.pipeline.stages enables no installed stage. Check the configured stage names.");
        }
        this.executor = executor;
        this.worker = worker;
    }

    public void submit(UUID documentId) {
        try {
            executor.execute(() -> run(documentId));
        } catch (TaskRejectedException ex) {
            log.warn("Document pipeline queue is full; rejecting documentId={}", documentId);
            worker.markFailed(documentId,
                    "Processing is busy right now. Please retry this document in a moment.");
        }
    }

    void run(UUID documentId) {
        try {
            for (DocumentProcessingStage stage : stages) {
                worker.markStatus(documentId, stage.type().inProgressStatus());
                stage.process(documentId);
            }
            worker.markSettled(documentId, pipelineProperties.restingStatus());
            log.info("Document processing finished documentId={} status={} stages={}",
                    documentId, pipelineProperties.restingStatus(), stages.size());
        } catch (ApiException ex) {
            log.warn("Document processing failed documentId={} code={}", documentId, ex.code());
            worker.markFailed(documentId, ex.getMessage());
        } catch (Exception ex) {
            log.error("Document processing crashed documentId={}", documentId, ex);
            worker.markFailed(documentId, "Processing failed unexpectedly. Please try again.");
        }
    }
}
