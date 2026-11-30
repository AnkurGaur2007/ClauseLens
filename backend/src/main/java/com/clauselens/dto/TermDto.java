package com.clauselens.dto;

import java.util.List;
import java.util.UUID;

public record TermDto(
        UUID id,
        String term,
        String plainMeaning,
        String exampleUsage,
        String category,
        List<String> aliases) {
}
