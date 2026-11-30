package com.clauselens.dto;

import java.time.Instant;
import java.util.UUID;

public record RatingDto(UUID id, UUID clauseId, int rating, String notes, Instant updatedAt) {
}
