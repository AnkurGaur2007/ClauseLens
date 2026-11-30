package com.clauselens.document;

import com.clauselens.service.AnalysisService;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Runs the configured analysis method for the document and persists one new analysis run. */
@Component
@Order(300)
public class AnalysisStage implements DocumentProcessingStage {

    private final AnalysisService analysisService;

    public AnalysisStage(AnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    @Override
    public String name() {
        return "analysis";
    }

    @Override
    public PipelineStageType type() {
        return PipelineStageType.ANALYZE;
    }

    @Override
    public void process(UUID documentId) {
        // The service resolves the owning user from the document so the pipeline has no request context.
        analysisService.analyzeForPipeline(documentId);
    }
}
