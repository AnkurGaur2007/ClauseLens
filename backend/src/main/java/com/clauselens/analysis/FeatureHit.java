package com.clauselens.analysis;

/** A detected indicator with exact UTF-16 offsets into the analysed text. */
public record FeatureHit(String type, String text, int startOffset, int endOffset) {
}
