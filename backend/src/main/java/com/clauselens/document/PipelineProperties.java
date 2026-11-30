package com.clauselens.document;

import com.clauselens.entity.ProcessingStatus;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Which pipeline stages are enabled, in execution order. Prompt 2 enables only {@code EXTRACT};
 * later prompts append {@code SEGMENT} and {@code ANALYZE}. This is deliberately separate from the
 * scoring configuration version, which belongs to the analysis stage.
 */
@ConfigurationProperties(prefix = "clauselens.pipeline")
public record PipelineProperties(List<PipelineStageType> stages) {

    public PipelineProperties {
        stages = stages == null || stages.isEmpty()
                ? List.of(PipelineStageType.EXTRACT)
                : List.copyOf(stages);
    }

    public boolean enabled(PipelineStageType type) {
        return stages.contains(type);
    }

    /** The status a document rests at when the last enabled stage has finished. */
    public ProcessingStatus restingStatus() {
        return stages.get(stages.size() - 1).restingStatus();
    }
}
