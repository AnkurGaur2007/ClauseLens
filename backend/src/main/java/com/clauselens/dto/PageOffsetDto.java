package com.clauselens.dto;

/** Character range of one page inside the document's normalised text (UTF-16, end-exclusive). */
public record PageOffsetDto(int pageNumber, int startOffset, int endOffset) {
}
