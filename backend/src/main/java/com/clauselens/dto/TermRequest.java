package com.clauselens.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record TermRequest(
        @NotBlank(message = "Enter the term.")
        @Size(max = 200, message = "The term must be 200 characters or fewer.")
        String term,

        @NotBlank(message = "Enter a plain-English meaning.")
        @Size(max = 4000, message = "The meaning must be 4,000 characters or fewer.")
        String plainMeaning,

        @Size(max = 2000, message = "The example must be 2,000 characters or fewer.")
        String exampleUsage,

        @NotBlank(message = "Choose a category.")
        @Size(max = 40, message = "The category must be 40 characters or fewer.")
        String category,

        List<@Size(max = 200, message = "Each alias must be 200 characters or fewer.") String> aliases) {
}
