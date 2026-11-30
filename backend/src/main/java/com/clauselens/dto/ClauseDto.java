package com.clauselens.dto;

import java.util.List;
import java.util.UUID;

/**
 * One segmented clause. Offsets are UTF-16 into the document's normalised text,
 * start-inclusive/end-exclusive. {@code originalText} equals that slice exactly.
 */
public record ClauseDto(
        UUID id,
        UUID documentId,
        UUID parentClauseId,
        String clauseNumber,
        String heading,
        Integer pageNumber,
        int sequenceNumber,
        int startOffset,
        int endOffset,
        String originalText,
        String clauseType,
        int depth,
        List<String> flags) {
}
