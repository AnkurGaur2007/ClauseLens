package com.clauselens.dto;

import java.util.List;
import java.util.UUID;

/**
 * The normalised extracted text plus the page-to-offset map. Offsets are UTF-16 code units,
 * start-inclusive and end-exclusive, into {@code text}.
 */
public record DocumentTextDto(
        UUID documentId,
        String text,
        List<PageOffsetDto> pages,
        ExtractionInfoDto extraction) {
}
