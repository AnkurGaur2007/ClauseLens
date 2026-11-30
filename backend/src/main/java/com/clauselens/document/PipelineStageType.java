package com.clauselens.document;

import com.clauselens.entity.ProcessingStatus;

/**
 * The configurable pipeline stages. The stage's resting status is the document status a client
 * should stop polling at when this is the last enabled stage; the in-progress status is set before
 * the stage runs.
 */
public enum PipelineStageType {
    EXTRACT(ProcessingStatus.EXTRACTING, ProcessingStatus.EXTRACTED),
    SEGMENT(ProcessingStatus.SEGMENTING, ProcessingStatus.SEGMENTED),
    ANALYZE(ProcessingStatus.ANALYZING, ProcessingStatus.COMPLETED);

    private final ProcessingStatus inProgressStatus;
    private final ProcessingStatus restingStatus;

    PipelineStageType(ProcessingStatus inProgressStatus, ProcessingStatus restingStatus) {
        this.inProgressStatus = inProgressStatus;
        this.restingStatus = restingStatus;
    }

    public ProcessingStatus inProgressStatus() {
        return inProgressStatus;
    }

    public ProcessingStatus restingStatus() {
        return restingStatus;
    }
}
