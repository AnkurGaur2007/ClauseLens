package com.clauselens.document;

/** Page range in the normalised text: start-inclusive, end-exclusive, UTF-16 code units. */
public record PageRange(int pageNumber, int startOffset, int endOffset) {
}
