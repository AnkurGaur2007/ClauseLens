package com.clauselens.controller;

import com.clauselens.dto.ApiEnvelope;
import com.clauselens.dto.ClauseDto;
import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import com.clauselens.security.AuthPrincipal;
import com.clauselens.service.ClauseService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
public class ClauseController {

    private final ClauseService clauseService;

    public ClauseController(ClauseService clauseService) {
        this.clauseService = clauseService;
    }

    @GetMapping("/api/documents/{id}/clauses")
    public ResponseEntity<ApiEnvelope<List<ClauseDto>>> list(
            @AuthenticationPrincipal AuthPrincipal principal,
            @PathVariable UUID id) {
        return ResponseEntity.ok(ApiEnvelope.ok(clauseService.listForDocument(require(principal).userId(), id)));
    }

    @GetMapping("/api/clauses/{id}")
    public ResponseEntity<ApiEnvelope<ClauseDto>> get(
            @AuthenticationPrincipal AuthPrincipal principal,
            @PathVariable UUID id) {
        return ResponseEntity.ok(ApiEnvelope.ok(clauseService.get(require(principal).userId(), id)));
    }

    private AuthPrincipal require(AuthPrincipal principal) {
        if (principal == null) {
            throw new ApiException(ErrorCode.AUTH_REQUIRED, "Sign in to continue.");
        }
        return principal;
    }
}
