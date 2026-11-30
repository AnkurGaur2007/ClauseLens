package com.clauselens.document;

import java.util.UUID;

/**
 * One step of the document pipeline. Stages are ordered Spring beans; later prompts add
 * segmentation and analysis stages without touching upload plumbing.
 *
 * <p>Each stage runs in its own transaction.
 */
public interface DocumentProcessingStage {

    String name();

    PipelineStageType type();

    void process(UUID documentId);
}
