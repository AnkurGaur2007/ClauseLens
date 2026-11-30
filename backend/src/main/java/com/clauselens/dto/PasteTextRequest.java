package com.clauselens.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasteTextRequest(
        @Size(max = 200, message = "Title must be 200 characters or fewer.")
        String title,

        @NotBlank(message = "Paste the agreement text first.")
        @Size(max = 200000, message = "Pasted text must be 200,000 characters or fewer.")
        String text) {
}
