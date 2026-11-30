package com.clauselens.controller;

import com.clauselens.dto.AnalysisDto;
import com.clauselens.dto.AnalysisRunDto;
import com.clauselens.dto.ApiEnvelope;
import com.clauselens.dto.DashboardDto;
import com.clauselens.dto.MethodologyDto;
import com.clauselens.dto.RatingDto;
import com.clauselens.dto.RatingRequest;
import com.clauselens.dto.SummaryDto;
import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import com.clauselens.security.AuthPrincipal;
import com.clauselens.service.AnalysisService;
import com.clauselens.service.ReportingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
public class AnalysisController {

    private final AnalysisService analysisService;
    private final ReportingService reporting;

    public AnalysisController(AnalysisService analysisService, ReportingService reporting) {
        this.analysisService = analysisService;
        this.reporting = reporting;
    }

    @GetMapping("/api/clauses/{id}/analysis")
    public ResponseEntity<ApiEnvelope<AnalysisDto>> clauseAnalysis(
            @AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID id) {
        return ResponseEntity.ok(ApiEnvelope.ok(analysisService.latestForClause(require(principal).userId(), id)));
    }

    @GetMapping("/api/clauses/{id}/explanation")
    public ResponseEntity<ApiEnvelope<AnalysisDto.ExplanationDto>> explanation(
            @AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID id) {
        return ResponseEntity.ok(ApiEnvelope.ok(
                analysisService.explanationForClause(require(principal).userId(), id)));
    }

    @GetMapping("/api/documents/{id}/analysis/latest")
    public ResponseEntity<ApiEnvelope<AnalysisRunDto>> latestRun(
            @AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID id) {
        return ResponseEntity.ok(ApiEnvelope.ok(analysisService.latestRun(require(principal).userId(), id)));
    }

    @GetMapping("/api/documents/{id}/summary")
    public ResponseEntity<ApiEnvelope<SummaryDto>> summary(
            @AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID id) {
        return ResponseEntity.ok(ApiEnvelope.ok(reporting.summary(require(principal).userId(), id)));
    }

    @PostMapping("/api/documents/{id}/reanalyze")
    public ResponseEntity<ApiEnvelope<AnalysisRunDto>> reanalyze(
            @AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID id) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(ApiEnvelope.ok(analysisService.analyze(require(principal).userId(), id)));
    }

    @GetMapping("/api/dashboard/statistics")
    public ResponseEntity<ApiEnvelope<DashboardDto>> dashboard(
            @AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.ok(ApiEnvelope.ok(reporting.dashboard(require(principal).userId())));
    }

    @GetMapping("/api/methodology")
    public ResponseEntity<ApiEnvelope<MethodologyDto>> methodology() {
        return ResponseEntity.ok(ApiEnvelope.ok(reporting.methodology()));
    }

    @PostMapping("/api/clauses/{id}/rating")
    public ResponseEntity<ApiEnvelope<RatingDto>> rate(
            @AuthenticationPrincipal AuthPrincipal principal, @PathVariable UUID id,
            @Valid @RequestBody RatingRequest request) {
        return ResponseEntity.ok(ApiEnvelope.ok(reporting.rate(require(principal).userId(), id, request)));
    }

    @GetMapping("/api/research/export")
    public ResponseEntity<String> export(
            @AuthenticationPrincipal AuthPrincipal principal,
            @RequestParam UUID documentId,
            @RequestParam(defaultValue = "json") String format) {
        if (!format.equalsIgnoreCase("csv") && !format.equalsIgnoreCase("json")) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "format must be csv or json.");
        }
        ReportingService.Export export = reporting.export(require(principal).userId(), documentId, format);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(export.contentType()))
                .header("Content-Disposition", "attachment; filename=\"" + export.filename() + "\"")
                .body(export.body());
    }

    private AuthPrincipal require(AuthPrincipal principal) {
        if (principal == null) {
            throw new ApiException(ErrorCode.AUTH_REQUIRED, "Sign in to continue.");
        }
        return principal;
    }
}
