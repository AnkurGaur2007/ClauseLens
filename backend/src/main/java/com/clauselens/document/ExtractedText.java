package com.clauselens.document;

import java.util.List;

/**
 * Normalised extraction result. {@code pageCount} is 0 for formats without page semantics (DOCX).
 */
public record ExtractedText(String text, List<PageRange> pages, int pageCount, String method) {
}
