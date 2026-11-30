package com.clauselens.dto;

import com.clauselens.utility.RequestIds;

import java.time.Instant;

/**
 * The single response envelope used by every endpoint: {@code {data, error, meta}}.
 * Exactly one of {@code data} and {@code error} is non-null.
 */
public record ApiEnvelope<T>(T data, ApiError error, ApiMeta meta) {

    public static <T> ApiEnvelope<T> ok(T data) {
        return new ApiEnvelope<>(data, null, ApiMeta.now(null));
    }

    public static <T> ApiEnvelope<T> ok(T data, PageMetaDto page) {
        return new ApiEnvelope<>(data, null, ApiMeta.now(page));
    }

    public static <T> ApiEnvelope<T> error(ApiError error) {
        return new ApiEnvelope<>(null, error, ApiMeta.now(null));
    }

    public static <T> ApiEnvelope<T> error(String code, String message) {
        return error(new ApiError(code, message, null));
    }

    public record ApiMeta(String requestId, String timestamp, PageMetaDto page) {
        static ApiMeta now(PageMetaDto page) {
            return new ApiMeta(RequestIds.current(), Instant.now().toString(), page);
        }
    }
}
