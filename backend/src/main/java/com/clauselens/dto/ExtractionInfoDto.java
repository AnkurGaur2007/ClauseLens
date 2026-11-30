package com.clauselens.dto;

import java.time.Instant;

public record ExtractionInfoDto(String method, int charCount, int wordCount, Instant extractedAt) {
}
