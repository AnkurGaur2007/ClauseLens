package com.clauselens.controller;

import com.clauselens.dto.ApiEnvelope;
import com.clauselens.dto.TermDto;
import com.clauselens.dto.TermRequest;
import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import com.clauselens.service.LegalTermService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/terms")
public class LegalTermController {

    private static final int MAX_PAGE_SIZE = 100;

    private final LegalTermService terms;

    public LegalTermController(LegalTermService terms) {
        this.terms = terms;
    }

    @GetMapping
    public ResponseEntity<ApiEnvelope<List<TermDto>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category) {
        if (page < 1) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "page must be 1 or greater.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED,
                    "size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        LegalTermService.TermPage result = terms.list(page, size, search, category);
        return ResponseEntity.ok(ApiEnvelope.ok(result.items(), result.page()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiEnvelope<TermDto>> get(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiEnvelope.ok(terms.get(id)));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiEnvelope<TermDto>> create(@Valid @RequestBody TermRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiEnvelope.ok(terms.create(request)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiEnvelope<TermDto>> update(@PathVariable UUID id,
                                                       @Valid @RequestBody TermRequest request) {
        return ResponseEntity.ok(ApiEnvelope.ok(terms.update(id, request)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        terms.delete(id);
        return ResponseEntity.noContent().build();
    }
}
