package com.clauselens.controller;

import com.clauselens.dto.ApiEnvelope;
import com.clauselens.dto.DocumentDetailDto;
import com.clauselens.dto.DocumentSummaryDto;
import com.clauselens.dto.DocumentTextDto;
import com.clauselens.dto.PasteTextRequest;
import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import com.clauselens.security.AuthPrincipal;
import com.clauselens.service.DocumentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> SORT_FIELDS = Set.of("uploadedAt", "title");
    private static final Set<String> SORT_DIRECTIONS = Set.of("asc", "desc");

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping(value = {"/upload", "/analyze"}, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiEnvelope<DocumentSummaryDto>> upload(
            @AuthenticationPrincipal AuthPrincipal principal,
            @RequestPart("file") MultipartFile file) {
        DocumentSummaryDto document = documentService.upload(requirePrincipal(principal).userId(), file);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiEnvelope.ok(document));
    }

    @PostMapping(value = {"/text", "/analyze-text"}, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiEnvelope<DocumentSummaryDto>> submitText(
            @AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody PasteTextRequest request) {
        DocumentSummaryDto document = documentService.submitText(requirePrincipal(principal).userId(), request);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiEnvelope.ok(document));
    }

    @GetMapping
    public ResponseEntity<ApiEnvelope<List<DocumentSummaryDto>>> list(
            @AuthenticationPrincipal AuthPrincipal principal,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "uploadedAt") String sort,
            @RequestParam(defaultValue = "desc") String direction) {
        if (page < 1) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "page must be 1 or greater.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED,
                    "size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        if (!SORT_FIELDS.contains(sort)) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED,
                    "sort must be one of: uploadedAt, title.");
        }
        if (!SORT_DIRECTIONS.contains(direction.toLowerCase(java.util.Locale.ROOT))) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "direction must be asc or desc.");
        }
        DocumentService.DocumentList result = documentService.list(
                requirePrincipal(principal).userId(), page, size, search, sort, direction);
        return ResponseEntity.ok(ApiEnvelope.ok(result.items(), result.page()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiEnvelope<DocumentDetailDto>> get(
            @AuthenticationPrincipal AuthPrincipal principal,
            @PathVariable UUID id) {
        DocumentDetailDto document = documentService.get(requirePrincipal(principal).userId(), id);
        return ResponseEntity.ok(ApiEnvelope.ok(document));
    }

    @GetMapping("/{id}/text")
    public ResponseEntity<ApiEnvelope<DocumentTextDto>> text(
            @AuthenticationPrincipal AuthPrincipal principal,
            @PathVariable UUID id) {
        DocumentTextDto text = documentService.getText(requirePrincipal(principal).userId(), id);
        return ResponseEntity.ok(ApiEnvelope.ok(text));
    }

    @PostMapping("/{id}/retry")
    public ResponseEntity<ApiEnvelope<DocumentDetailDto>> retry(
            @AuthenticationPrincipal AuthPrincipal principal,
            @PathVariable UUID id) {
        DocumentDetailDto document = documentService.retry(requirePrincipal(principal).userId(), id);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiEnvelope.ok(document));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthPrincipal principal,
            @PathVariable UUID id) {
        documentService.delete(requirePrincipal(principal).userId(), id);
        return ResponseEntity.noContent().build();
    }

    private AuthPrincipal requirePrincipal(AuthPrincipal principal) {
        if (principal == null) {
            throw new ApiException(ErrorCode.AUTH_REQUIRED, "Sign in to continue.");
        }
        return principal;
    }
}
