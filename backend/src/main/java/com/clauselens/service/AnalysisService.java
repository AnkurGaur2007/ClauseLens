package com.clauselens.service;

import com.clauselens.analysis.ClauseFeatureExtractor;
import com.clauselens.analysis.ClauseFeatures;
import com.clauselens.analysis.ClauseScore;
import com.clauselens.analysis.ComplexityScorer;
import com.clauselens.analysis.FeatureHit;
import com.clauselens.analysis.LegalTermMatcher;
import com.clauselens.analysis.ReadabilityCalculator;
import com.clauselens.analysis.ReadabilityResult;
import com.clauselens.analysis.ScoringConfig;
import com.clauselens.dto.AnalysisDto;
import com.clauselens.dto.AnalysisRunDto;
import com.clauselens.entity.AnalysisRun;
import com.clauselens.entity.AppUser;
import com.clauselens.entity.Clause;
import com.clauselens.entity.ClauseAnalysis;
import com.clauselens.entity.ClauseExplanation;
import com.clauselens.entity.DetectedTerm;
import com.clauselens.entity.Document;
import com.clauselens.entity.LegalTerm;
import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import com.clauselens.explanation.ExplanationContext;
import com.clauselens.explanation.ExplanationResult;
import com.clauselens.explanation.RuleBasedExplanationProvider;
import com.clauselens.nlp.SentenceSplitter;
import com.clauselens.repository.AnalysisRunRepository;
import com.clauselens.repository.AppUserRepository;
import com.clauselens.repository.ClauseAnalysisRepository;
import com.clauselens.repository.ClauseExplanationRepository;
import com.clauselens.repository.ClauseRepository;
import com.clauselens.repository.DetectedTermRepository;
import com.clauselens.repository.DocumentRepository;
import com.clauselens.repository.LegalTermRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Runs the deterministic analysis, persists it, and reads persisted results. */
@Service
public class AnalysisService {

    private final AppUserRepository users;
    private final DocumentRepository documents;
    private final ClauseRepository clauses;
    private final AnalysisRunRepository runs;
    private final ClauseAnalysisRepository analyses;
    private final DetectedTermRepository detectedTerms;
    private final ClauseExplanationRepository explanations;
    private final LegalTermRepository dictionary;
    private final ClauseFeatureExtractor extractor;
    private final ComplexityScorer scorer;
    private final ReadabilityCalculator readability;
    private final RuleBasedExplanationProvider explainer;
    private final SentenceSplitter sentenceSplitter;
    private final ScoringConfig config;

    public AnalysisService(AppUserRepository users, DocumentRepository documents, ClauseRepository clauses,
                           AnalysisRunRepository runs, ClauseAnalysisRepository analyses,
                           DetectedTermRepository detectedTerms, ClauseExplanationRepository explanations,
                           LegalTermRepository dictionary, ClauseFeatureExtractor extractor,
                           ComplexityScorer scorer, ReadabilityCalculator readability,
                           RuleBasedExplanationProvider explainer, SentenceSplitter sentenceSplitter,
                           ScoringConfig config) {
        this.users = users;
        this.documents = documents;
        this.clauses = clauses;
        this.runs = runs;
        this.analyses = analyses;
        this.detectedTerms = detectedTerms;
        this.explanations = explanations;
        this.dictionary = dictionary;
        this.extractor = extractor;
        this.scorer = scorer;
        this.readability = readability;
        this.explainer = explainer;
        this.sentenceSplitter = sentenceSplitter;
        this.config = config;
    }

    /** Creates and persists a new run. Old runs are kept so methods and configs can be compared. */
    @Transactional
    public AnalysisRunDto analyze(UUID userId, UUID documentId) {
        AppUser user = requireUser(userId);
        Document document = documents.findByIdAndUser(documentId, user)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Document not found."));
        List<Clause> documentClauses = clauses.findByDocumentIdOrderBySequenceNumberAsc(documentId);
        if (documentClauses.isEmpty()) {
            throw new ApiException(ErrorCode.DOCUMENT_NOT_READY,
                    "This document has no segmented clauses to analyse.");
        }
        List<LegalTermMatcher.Entry> entries = dictionary.findAll(Sort.by("term")).stream()
                .map(term -> new LegalTermMatcher.Entry(term.getTerm(),
                        term.getAliases() == null ? List.of() : List.copyOf(term.getAliases()),
                        term.getCategory()))
                .toList();
        Map<String, LegalTerm> definitions = definitions();

        long runStart = System.nanoTime();
        AnalysisRun run = runs.saveAndFlush(
                new AnalysisRun(document, config.version(), config.method(), sentenceSplitter.backend()));
        for (Clause clause : documentClauses) {
            persistClause(run, clause, entries, definitions);
        }
        int totalMs = (int) ((System.nanoTime() - runStart) / 1_000_000);
        run.complete(totalMs);
        return toRunDto(run);
    }

    /** Pipeline entry point: resolves the owner from the document, then runs the same analysis. */
    @Transactional
    public void analyzeForPipeline(UUID documentId) {
        Document document = documents.findById(documentId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Document not found."));
        analyze(document.getUser().getId(), documentId);
    }

    private void persistClause(AnalysisRun run, Clause clause, List<LegalTermMatcher.Entry> entries,
                               Map<String, LegalTerm> definitions) {
        long start = System.nanoTime();
        ClauseFeatures features = extractor.extract(clause.getOriginalText(), entries);
        ReadabilityResult reading = readability.calculate(clause.getOriginalText());
        ClauseScore score = scorer.score(features, clause.getClauseType());

        ClauseAnalysis analysis = analyses.saveAndFlush(new ClauseAnalysis(
                clause, run, score.score(), score.category(), score.unavailableReason(), score.lowConfidence(),
                features.sentenceCount(), features.wordCount(), features.averageSentenceLength(),
                (int) Math.round(features.difficultWordRatio() * features.wordCount()),
                features.legalTermCount(), reading.fleschReadingEase(), reading.fleschKincaidGrade(),
                new LinkedHashMap<String, Object>(score.indicatorScores()), featuresMap(features),
                warnings(score), breakdown(score),
                config.version(), (int) ((System.nanoTime() - start) / 1_000_000)));

        List<ExplanationContext.DetectedTermView> termViews = new ArrayList<>();
        for (FeatureHit hit : features.legalTerms()) {
            LegalTerm definition = definitions.get(hit.text().toLowerCase(Locale.ROOT));
            String term = definition == null ? hit.text() : definition.getTerm();
            String category = definition == null ? "GENERAL" : definition.getCategory();
            String meaning = definition == null
                    ? "A general meaning that may differ in your specific agreement."
                    : definition.getPlainMeaning();
            detectedTerms.save(new DetectedTerm(analysis, term, category, meaning,
                    hit.startOffset(), hit.endOffset()));
            termViews.add(new ExplanationContext.DetectedTermView(term, category, meaning,
                    hit.startOffset(), hit.endOffset()));
        }

        ExplanationResult result = explainer.explain(
                new ExplanationContext(clause.getOriginalText(), features, score, reading, termViews));
        explanations.save(new ClauseExplanation(analysis, result.simplifiedText(), result.whyHard(),
                result.generatedBy(), preservation(result.preservationCheck())));
    }

    @Transactional(readOnly = true)
    public AnalysisDto latestForClause(UUID userId, UUID clauseId) {
        Clause clause = requireClause(userId, clauseId);
        ClauseAnalysis analysis = analyses.findFirstByClauseIdOrderByAnalysisRunStartedAtDesc(clause.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND,
                        "This clause has not been analysed yet."));
        return toDto(analysis);
    }

    @Transactional(readOnly = true)
    public AnalysisDto.ExplanationDto explanationForClause(UUID userId, UUID clauseId) {
        Clause clause = requireClause(userId, clauseId);
        ClauseAnalysis analysis = analyses.findFirstByClauseIdOrderByAnalysisRunStartedAtDesc(clause.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND,
                        "This clause has not been analysed yet."));
        ClauseExplanation explanation = explanations
                .findFirstByClauseAnalysisIdOrderByCreatedAtDesc(analysis.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "No explanation was stored."));
        return toExplanationDto(explanation, analysis);
    }

    @Transactional(readOnly = true)
    public Clause requireClause(UUID userId, UUID clauseId) {
        return clauses.findByIdAndOwner(clauseId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Clause not found."));
    }

    @Transactional(readOnly = true)
    public AnalysisRunDto latestRun(UUID userId, UUID documentId) {
        AppUser user = requireUser(userId);
        documents.findByIdAndUser(documentId, user)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Document not found."));
        return runs.findFirstByDocumentIdOrderByStartedAtDesc(documentId)
                .map(this::toRunDto)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "This document has not been analysed yet."));
    }

    @Transactional(readOnly = true)
    public AnalysisDto toDto(ClauseAnalysis analysis) {
        ClauseExplanation explanation = explanations
                .findFirstByClauseAnalysisIdOrderByCreatedAtDesc(analysis.getId()).orElse(null);
        return new AnalysisDto(analysis.getId(), analysis.getClause().getId(),
                analysis.getAnalysisRun().getId(), analysis.getComplexityScore(),
                analysis.getComplexityCategory(), analysis.getScoreUnavailableReason(),
                analysis.isLowConfidence(), analysis.getSentenceCount(), analysis.getWordCount(),
                analysis.getAvgSentenceLength(), analysis.getDifficultWordCount(),
                analysis.getLegalTermCount(), analysis.getFleschReadingEase(),
                analysis.getFleschKincaidGrade(), analysis.getIndicatorScores(), analysis.getFeatures(),
                analysis.getWarnings(), analysis.getScoreBreakdown(), analysis.getConfigVersion(),
                analysis.getProcessingMs(), detectedTerms(analysis.getId()),
                explanation == null ? null : toExplanationDto(explanation, analysis),
                analysis.getAnalysisRun().getStartedAt());
    }

    public AnalysisRunDto toRunDto(AnalysisRun run) {
        return new AnalysisRunDto(run.getId(), run.getDocument().getId(), run.getConfigVersion(),
                run.getMethodName(), run.getNlpBackend(), run.getStartedAt(), run.getFinishedAt(),
                run.getProcessingMs(), run.getStatus().name(), run.getErrorMessage());
    }

    private AnalysisDto.ExplanationDto toExplanationDto(ClauseExplanation explanation, ClauseAnalysis analysis) {
        Object passed = explanation.getPreservationCheck().get("passed");
        Object reasons = explanation.getPreservationCheck().get("reasons");
        List<String> reasonList = reasons instanceof List<?> list
                ? list.stream().map(String::valueOf).toList() : List.of();
        List<AnalysisDto.ExplanationResultDto> keyTerms = detectedTerms(analysis.getId()).stream()
                .map(term -> new AnalysisDto.ExplanationResultDto(term.term(), term.category(), term.definition()))
                .distinct()
                .toList();
        return new AnalysisDto.ExplanationDto(explanation.getId(), explanation.getExplanation(),
                explanation.getSimplifiedText(), keyTerms, Boolean.TRUE.equals(passed), reasonList,
                explanation.getGeneratedBy(), ExplanationResult.DISCLAIMER,
                analysis.getClause().getDocument().getUploadedAt());
    }

    private List<AnalysisDto.DetectedTermDto> detectedTerms(UUID analysisId) {
        return detectedTerms.findByClauseAnalysisIdOrderByStartOffsetAsc(analysisId).stream()
                .map(term -> new AnalysisDto.DetectedTermDto(term.getId(), term.getTerm(), term.getCategory(),
                        term.getDefinition(), term.getStartOffset(), term.getEndOffset()))
                .toList();
    }

    private AppUser requireUser(UUID userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "User not found."));
    }

    private Map<String, LegalTerm> definitions() {
        Map<String, LegalTerm> map = new LinkedHashMap<>();
        for (LegalTerm term : dictionary.findAll(Sort.by("term"))) {
            map.putIfAbsent(term.getTerm().toLowerCase(Locale.ROOT), term);
            if (term.getAliases() != null) {
                for (String alias : term.getAliases()) {
                    map.putIfAbsent(alias.toLowerCase(Locale.ROOT), term);
                }
            }
        }
        return map;
    }

    private static Map<String, Object> featuresMap(ClauseFeatures features) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("sentenceCount", features.sentenceCount());
        map.put("wordCount", features.wordCount());
        map.put("averageSentenceLength", features.averageSentenceLength());
        map.put("maxSentenceLength", features.maxSentenceLength());
        map.put("longSentenceCount", features.longSentenceCount());
        map.put("longWordRatio", features.longWordRatio());
        map.put("difficultWordRatio", features.difficultWordRatio());
        map.put("legalTermCount", features.legalTermCount());
        map.put("legalTermDensity", features.legalTermDensity());
        map.put("passiveVoiceCount", features.passiveVoiceCount());
        map.put("subordinateMarkerCount", features.subordinateMarkerCount());
        map.put("conjunctionDensity", features.conjunctionDensity());
        map.put("multipleConditionSentences", features.multipleConditionSentences());
        map.put("crossReferenceCount", features.crossReferenceCount());
        map.put("nestingIndicatorCount", features.nestingIndicatorCount());
        map.put("unclearPronounCount", features.unclearPronounCount());
        map.put("nlpBackend", features.nlpBackend());
        map.put("vagueQualifiers", hits(features.vagueQualifiers()));
        map.put("unspecifiedReferences", hits(features.unspecifiedReferences()));
        map.put("crossReferences", hits(features.crossReferences()));
        return map;
    }

    private static List<Map<String, Object>> hits(List<FeatureHit> hits) {
        return hits.stream().map(hit -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("text", hit.text());
            map.put("startOffset", hit.startOffset());
            map.put("endOffset", hit.endOffset());
            return map;
        }).toList();
    }

    private static List<Map<String, Object>> warnings(ClauseScore score) {
        return score.warnings().stream().map(warning -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("type", warning.type());
            map.put("message", warning.message());
            if (warning.startOffset() != null) {
                map.put("startOffset", warning.startOffset());
                map.put("endOffset", warning.endOffset());
            }
            return map;
        }).toList();
    }

    private static List<Map<String, Object>> breakdown(ClauseScore score) {
        return score.breakdown().stream().map(component -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("indicator", component.indicator());
            map.put("rawValues", component.rawValues());
            map.put("normalisedValue", component.normalisedValue());
            map.put("weight", component.weight());
            map.put("contribution", component.contribution());
            map.put("reason", component.reason());
            return map;
        }).toList();
    }

    private static Map<String, Object> preservation(ExplanationResult.PreservationCheck check) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("passed", check.passed());
        map.put("reasons", check.reasons());
        return map;
    }
}
