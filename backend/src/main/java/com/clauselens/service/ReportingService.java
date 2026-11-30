package com.clauselens.service;

import com.clauselens.analysis.ScoringConfig;
import com.clauselens.dto.DashboardDto;
import com.clauselens.dto.MethodologyDto;
import com.clauselens.dto.RatingDto;
import com.clauselens.dto.RatingRequest;
import com.clauselens.dto.SummaryDto;
import com.clauselens.entity.AnalysisRun;
import com.clauselens.entity.AppUser;
import com.clauselens.entity.Clause;
import com.clauselens.entity.ClauseAnalysis;
import com.clauselens.entity.ClauseExplanation;
import com.clauselens.entity.ClauseHumanRating;
import com.clauselens.entity.DetectedTerm;
import com.clauselens.entity.Document;
import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import com.clauselens.repository.AnalysisRunRepository;
import com.clauselens.repository.AppUserRepository;
import com.clauselens.repository.ClauseAnalysisRepository;
import com.clauselens.repository.ClauseExplanationRepository;
import com.clauselens.repository.ClauseHumanRatingRepository;
import com.clauselens.repository.ClauseRepository;
import com.clauselens.repository.DetectedTermRepository;
import com.clauselens.repository.DocumentRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Document summaries, dashboard aggregates, methodology, ratings and the research export. */
@Service
public class ReportingService {

    private static final String DISCLAIMER =
            "ClauseLens reports linguistic complexity only. It is informational assistance, not legal advice, "
                    + "and it never judges legality, fairness or enforceability.";

    private final AppUserRepository users;
    private final DocumentRepository documents;
    private final ClauseRepository clauses;
    private final AnalysisRunRepository runs;
    private final ClauseAnalysisRepository analyses;
    private final DetectedTermRepository terms;
    private final ClauseExplanationRepository explanations;
    private final ClauseHumanRatingRepository ratings;
    private final AnalysisService analysisService;
    private final ScoringConfig config;

    public ReportingService(AppUserRepository users, DocumentRepository documents, ClauseRepository clauses,
                            AnalysisRunRepository runs, ClauseAnalysisRepository analyses,
                            DetectedTermRepository terms, ClauseExplanationRepository explanations,
                            ClauseHumanRatingRepository ratings, AnalysisService analysisService,
                            ScoringConfig config) {
        this.users = users;
        this.documents = documents;
        this.clauses = clauses;
        this.runs = runs;
        this.analyses = analyses;
        this.terms = terms;
        this.explanations = explanations;
        this.ratings = ratings;
        this.analysisService = analysisService;
        this.config = config;
    }

    @Transactional(readOnly = true)
    public SummaryDto summary(UUID userId, UUID documentId) {
        AppUser user = requireUser(userId);
        documents.findByIdAndUser(documentId, user)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Document not found."));
        AnalysisRun run = latestRun(documentId);
        List<ClauseAnalysis> scored = analyses.findByAnalysisRunIdOrderByClauseSequenceNumberAsc(run.getId());
        Map<String, Integer> distribution = distribution();
        scored.stream().filter(item -> item.getComplexityCategory() != null)
                .forEach(item -> distribution.merge(item.getComplexityCategory(), 1, Integer::sum));

        double weighted = 0;
        int words = 0;
        for (ClauseAnalysis item : scored) {
            if (item.getComplexityScore() != null && item.getWordCount() > 0) {
                weighted += item.getComplexityScore() * item.getWordCount();
                words += item.getWordCount();
            }
        }
        Double overall = words == 0 ? null : round(weighted / words);
        List<SummaryDto.TopClause> top = scored.stream()
                .filter(item -> item.getComplexityScore() != null)
                .sorted(Comparator.comparingDouble(ClauseAnalysis::getComplexityScore).reversed())
                .limit(config.topClauses())
                .map(item -> new SummaryDto.TopClause(item.getClause().getId(),
                        item.getClause().getClauseNumber(), item.getClause().getHeading(),
                        item.getComplexityScore(), item.getComplexityCategory(),
                        excerpt(item.getClause().getOriginalText())))
                .toList();
        return new SummaryDto(documentId, run.getId(), run.getConfigVersion(), run.getMethodName(),
                run.getNlpBackend(), run.getStartedAt(), clauses.findByDocumentIdOrderBySequenceNumberAsc(documentId).size(),
                (int) scored.stream().filter(item -> item.getComplexityScore() != null).count(),
                overall, overall == null ? null : config.category(overall), distribution, top);
    }

    @Transactional(readOnly = true)
    public DashboardDto dashboard(UUID userId) {
        AppUser user = requireUser(userId);
        long clauseCount = clauses.countByDocumentUser(userId);
        long analysed = analyses.scoredClausesForUser(userId);
        Double average = analyses.averageForUser(userId);
        Map<String, Integer> distribution = distribution();
        analyses.distributionForUser(userId).forEach(row ->
                distribution.put(String.valueOf(row[0]), ((Number) row[1]).intValue()));
        List<DashboardDto.RecentDocument> recent = documents
                .findByUser(user, PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "uploadedAt")))
                .getContent().stream()
                .map(document -> {
                    Double score = runs.findFirstByDocumentIdOrderByStartedAtDesc(document.getId())
                            .map(run -> averageForRun(run.getId())).orElse(null);
                    return new DashboardDto.RecentDocument(document.getId(), document.getTitle(),
                            document.getProcessingStatus().name(), document.getUploadedAt(), score);
                })
                .toList();
        return new DashboardDto(documents.countByUser(user), clauseCount, analysed,
                average == null ? null : round(average), distribution.getOrDefault("HIGH", 0),
                distribution, recent);
    }

    @Transactional(readOnly = true)
    public MethodologyDto methodology() {
        List<MethodologyDto.Indicator> indicators = new ArrayList<>();
        Map<String, String> descriptions = Map.of(
                "sentenceLength", "Average sentence length plus the share of long sentences.",
                "vocabulary", "Difficult-word ratio (not in the common-word list) and long-word ratio.",
                "legalJargon", "Legal-term density per 100 words; defined terms are down-weighted.",
                "structural", "Passive voice, subordinate markers, conjunctions, conditions, cross-references, nesting.",
                "referenceClarity", "Vague qualifiers, unspecified references and unclear pronouns per sentence.");
        config.indicators().forEach((name, indicator) -> indicators.add(new MethodologyDto.Indicator(
                name, descriptions.getOrDefault(name, name), indicator.weight(), indicator.floor(),
                indicator.ceiling())));
        return new MethodologyDto(config.version(), config.method(),
                "Each clause is scored 0-100 by five indicators. Each indicator is linearly interpolated "
                        + "between its floor (0) and ceiling (100), then combined as a weighted mean.",
                indicators, new MethodologyDto.Bands(config.lowMax(), config.moderateMax()),
                List.of("Flesch Reading Ease = 206.835 - 1.015 * (words / sentences) - 84.6 * (syllables / words)",
                        "Flesch-Kincaid Grade = 0.39 * (words / sentences) + 11.8 * (syllables / words) - 15.59",
                        "Indicator score = clamp((value - floor) / (ceiling - floor) * 100, 0, 100)",
                        "Complexity = sum(weight_i * indicator_i) / sum(weight_i)"),
                List.of("English only.", "The readability formulas were calibrated on general prose, not legal text.",
                        "Passive voice, pronoun clarity and jargon detection are heuristics, not a full parse.",
                        "The dictionary is not exhaustive and is not context-aware beyond the documented rules.",
                        "No OCR, and no judgment about legality, fairness or enforceability.",
                        "Default floors, ceilings and weights are uncalibrated starting assumptions."),
                List.of(DISCLAIMER));
    }

    @Transactional
    public RatingDto rate(UUID userId, UUID clauseId, RatingRequest request) {
        AppUser user = requireUser(userId);
        Clause clause = clauses.findByIdAndOwner(clauseId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Clause not found."));
        ClauseHumanRating rating = ratings.findByClauseIdAndRaterId(clauseId, userId).orElse(null);
        if (rating == null) {
            rating = ratings.save(new ClauseHumanRating(clause, user, request.rating(), request.notes()));
        } else {
            rating.update(request.rating(), request.notes());
        }
        return new RatingDto(rating.getId(), clauseId, rating.getRating(), rating.getNotes(),
                rating.getUpdatedAt());
    }

    /** JSON or CSV research dataset, scoped to the requesting user. */
    @Transactional(readOnly = true)
    public Export export(UUID userId, UUID documentId, String format) {
        Document document = documents.findByIdAndUser(documentId, requireUser(userId))
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Document not found."));
        AnalysisRun run = latestRun(documentId);
        List<ClauseAnalysis> items = analyses.findByAnalysisRunIdOrderByClauseSequenceNumberAsc(run.getId());
        List<Map<String, Object>> rows = new ArrayList<>();
        for (ClauseAnalysis item : items) {
            Map<String, Object> row = new LinkedHashMap<>();
            Clause clause = item.getClause();
            row.put("clauseId", clause.getId());
            row.put("documentId", document.getId());
            row.put("clauseNumber", clause.getClauseNumber());
            row.put("text", clause.getOriginalText());
            row.put("features", item.getFeatures());
            row.put("subScores", item.getIndicatorScores());
            row.put("complexityScore", item.getComplexityScore());
            row.put("complexityCategory", item.getComplexityCategory());
            row.put("configVersion", item.getConfigVersion());
            row.put("methodName", run.getMethodName());
            row.put("nlpBackend", run.getNlpBackend());
            row.put("warnings", item.getWarnings());
            row.put("detectedTerms", terms.findByClauseAnalysisIdOrderByStartOffsetAsc(item.getId()).stream()
                    .map(term -> Map.of("term", term.getTerm(), "category", term.getCategory(),
                            "definition", term.getDefinition() == null ? "" : term.getDefinition(),
                            "startOffset", term.getStartOffset(), "endOffset", term.getEndOffset()))
                    .toList());
            ClauseExplanation explanation = explanations
                    .findFirstByClauseAnalysisIdOrderByCreatedAtDesc(item.getId()).orElse(null);
            row.put("explanation", explanation == null ? null : explanation.getExplanation());
            row.put("simplifiedText", explanation == null ? null : explanation.getSimplifiedText());
            row.put("generatedBy", explanation == null ? null : explanation.getGeneratedBy());
            row.put("processingMs", item.getProcessingMs());
            row.put("humanRatings", ratings.findByClauseId(clause.getId()).stream()
                    .map(rating -> Map.of("rating", rating.getRating(),
                            "notes", rating.getNotes() == null ? "" : rating.getNotes()))
                    .toList());
            rows.add(row);
        }
        if ("csv".equalsIgnoreCase(format)) {
            return new Export("text/csv", csv(rows), "clauselens-export.csv");
        }
        return new Export("application/json", json(rows), "clauselens-export.json");
    }

    public record Export(String contentType, String body, String filename) {
    }

    private AnalysisRun latestRun(UUID documentId) {
        return runs.findFirstByDocumentIdOrderByStartedAtDesc(documentId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "This document has not been analysed yet."));
    }

    private Double averageForRun(UUID runId) {
        List<ClauseAnalysis> items = analyses.findByAnalysisRunIdOrderByClauseSequenceNumberAsc(runId);
        double sum = 0;
        int words = 0;
        for (ClauseAnalysis item : items) {
            if (item.getComplexityScore() != null && item.getWordCount() > 0) {
                sum += item.getComplexityScore() * item.getWordCount();
                words += item.getWordCount();
            }
        }
        return words == 0 ? null : round(sum / words);
    }

    private static Map<String, Integer> distribution() {
        Map<String, Integer> distribution = new LinkedHashMap<>();
        distribution.put("LOW", 0);
        distribution.put("MODERATE", 0);
        distribution.put("HIGH", 0);
        return distribution;
    }

    private static String csv(List<Map<String, Object>> rows) {
        if (rows.isEmpty()) {
            return "clauseId,documentId,clauseNumber,text\n";
        }
        List<String> columns = List.of("clauseId", "documentId", "clauseNumber", "text", "features",
                "subScores", "complexityScore", "complexityCategory", "configVersion", "methodName",
                "nlpBackend", "warnings", "detectedTerms", "explanation", "simplifiedText", "generatedBy",
                "processingMs", "humanRatings");
        StringBuilder out = new StringBuilder(String.join(",", columns)).append('\n');
        for (Map<String, Object> row : rows) {
            List<String> cells = new ArrayList<>();
            for (String column : columns) {
                cells.add(csvCell(row.get(column)));
            }
            out.append(String.join(",", cells)).append('\n');
        }
        return out.toString();
    }

    private static String csvCell(Object value) {
        if (value == null) {
            return "";
        }
        String text = value instanceof Map || value instanceof List ? json(value) : String.valueOf(value);
        // Formula injection guard: a spreadsheet must never evaluate document text as a formula.
        if (!text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    private static String json(Object value) {
        try {
            return new tools.jackson.databind.ObjectMapper().writeValueAsString(value);
        } catch (tools.jackson.core.JacksonException ex) {
            return String.valueOf(value);
        }
    }

    private static String excerpt(String text) {
        String value = text.replaceAll("\\s+", " ").strip();
        return value.length() <= 160 ? value : value.substring(0, 157) + "...";
    }

    private AppUser requireUser(UUID userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "User not found."));
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
