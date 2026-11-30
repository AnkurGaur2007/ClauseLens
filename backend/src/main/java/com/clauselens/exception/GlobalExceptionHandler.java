package com.clauselens.exception;

import com.clauselens.dto.ApiEnvelope;
import com.clauselens.dto.ApiError;
import com.clauselens.utility.RequestIds;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiEnvelope<Void>> handleApiException(ApiException ex) {
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(ex.code().status());
        if (ex.details() != null && ex.details().get("retryAfterSeconds") instanceof Number retryAfter) {
            builder.header(org.springframework.http.HttpHeaders.RETRY_AFTER, retryAfter.toString());
        }
        return builder.body(ApiEnvelope.error(new ApiError(ex.code().name(), ex.getMessage(), ex.details())));
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<ApiEnvelope<Void>> handleAccessDenied(
            org.springframework.security.access.AccessDeniedException ex) {
        return ResponseEntity.status(ErrorCode.FORBIDDEN.status()).body(ApiEnvelope.error(new ApiError(
                ErrorCode.FORBIDDEN.name(),
                "You do not have permission to perform that action.",
                null)));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiEnvelope<Void>> handleValidation(MethodArgumentNotValidException ex) {
        List<Map<String, String>> fields = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> {
                    Map<String, String> item = new LinkedHashMap<>();
                    item.put("field", error.getField());
                    item.put("message", error.getDefaultMessage() == null ? "Invalid value" : error.getDefaultMessage());
                    return item;
                })
                .toList();
        ApiError error = new ApiError(
                ErrorCode.VALIDATION_FAILED.name(),
                "Some fields need attention.",
                Map.of("fields", fields));
        return ResponseEntity.badRequest().body(ApiEnvelope.error(error));
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ApiEnvelope<Void>> handleMissingPart(MissingServletRequestPartException ex) {
        return badRequest("Choose a PDF or DOCX file to upload.");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiEnvelope<Void>> handleTooLarge(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(ErrorCode.PAYLOAD_TOO_LARGE.status())
                .body(ApiEnvelope.error(new ApiError(
                        ErrorCode.PAYLOAD_TOO_LARGE.name(),
                        "That file is larger than the configured upload limit.",
                        null)));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiEnvelope<Void>> handleUnreadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(ApiEnvelope.error(new ApiError(
                ErrorCode.MALFORMED_REQUEST.name(),
                "The request body could not be read as JSON.",
                null)));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiEnvelope<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return badRequest("The value '" + ex.getName() + "' is not valid.");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiEnvelope<Void>> handleNoResource(NoResourceFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiEnvelope.error(new ApiError(ErrorCode.NOT_FOUND.name(), "Resource not found.", null)));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiEnvelope<Void>> handleMethod(HttpRequestMethodNotSupportedException ex) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(ApiEnvelope.error(new ApiError(
                ErrorCode.METHOD_NOT_ALLOWED.name(),
                "That HTTP method is not supported for this endpoint.",
                null)));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiEnvelope<Void>> handleUnexpected(Exception ex) {
        String requestId = RequestIds.current();
        // Exception messages and stack traces may contain file paths; they stay in server logs.
        log.error("Unhandled exception (requestId={})", requestId, ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ApiEnvelope.error(new ApiError(
                ErrorCode.INTERNAL_ERROR.name(),
                "Something went wrong. Quote request " + requestId + " if you contact support.",
                null)));
    }

    private ResponseEntity<ApiEnvelope<Void>> badRequest(String message) {
        return ResponseEntity.badRequest().body(ApiEnvelope.error(new ApiError(
                ErrorCode.VALIDATION_FAILED.name(),
                message,
                null)));
    }
}
