package com.clauselens.exception;

import org.springframework.http.HttpStatus;

/** Stable machine-readable error codes shared with the frontend. */
public enum ErrorCode {

    VALIDATION_FAILED(HttpStatus.BAD_REQUEST),
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED),
    AUTH_REQUIRED(HttpStatus.UNAUTHORIZED),
    CSRF_ORIGIN_REJECTED(HttpStatus.FORBIDDEN),
    FORBIDDEN(HttpStatus.FORBIDDEN),
    NOT_FOUND(HttpStatus.NOT_FOUND),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED),
    EMAIL_ALREADY_REGISTERED(HttpStatus.CONFLICT),
    DOCUMENT_NOT_READY(HttpStatus.CONFLICT),
    TERM_ALREADY_EXISTS(HttpStatus.CONFLICT),
    DOCUMENT_NOT_RETRYABLE(HttpStatus.CONFLICT),
    PAYLOAD_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE),
    UNSUPPORTED_FILE_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE),
    ENCRYPTED_DOCUMENT(HttpStatus.UNPROCESSABLE_CONTENT),
    CORRUPT_DOCUMENT(HttpStatus.UNPROCESSABLE_CONTENT),
    EMPTY_FILE(HttpStatus.UNPROCESSABLE_CONTENT),
    NO_EXTRACTABLE_TEXT(HttpStatus.UNPROCESSABLE_CONTENT),
    DOCX_ARCHIVE_REJECTED(HttpStatus.UNPROCESSABLE_CONTENT),
    TOO_MANY_PAGES(HttpStatus.UNPROCESSABLE_CONTENT),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR),
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE);

    private final HttpStatus status;

    ErrorCode(HttpStatus status) {
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
