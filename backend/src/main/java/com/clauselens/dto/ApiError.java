package com.clauselens.dto;

import java.util.Map;

/**
 * Machine-readable error payload. {@code details} is free-form JSON and is used for
 * field validation problems, retry hints, and similar structured context.
 */
public record ApiError(String code, String message, Map<String, Object> details) {
}
