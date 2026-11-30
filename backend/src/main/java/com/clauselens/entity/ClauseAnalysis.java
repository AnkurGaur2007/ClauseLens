package com.clauselens.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Persisted per-clause result for one analysis run. Scores may be null with a reason. */
@Entity
@Table(name = "clause_analysis")
public class ClauseAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "clause_id", nullable = false)
    private Clause clause;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "analysis_run_id", nullable = false)
    private AnalysisRun analysisRun;

    @Column(name = "complexity_score")
    private Double complexityScore;

    @Column(name = "complexity_category", length = 20)
    private String complexityCategory;

    @Column(name = "score_unavailable_reason", columnDefinition = "text")
    private String scoreUnavailableReason;

    @Column(name = "low_confidence", nullable = false)
    private boolean lowConfidence;

    @Column(name = "sentence_count", nullable = false)
    private int sentenceCount;

    @Column(name = "word_count", nullable = false)
    private int wordCount;

    @Column(name = "avg_sentence_length", nullable = false)
    private double avgSentenceLength;

    @Column(name = "difficult_word_count", nullable = false)
    private int difficultWordCount;

    @Column(name = "legal_term_count", nullable = false)
    private int legalTermCount;

    @Column(name = "flesch_reading_ease")
    private Double fleschReadingEase;

    @Column(name = "flesch_kincaid_grade")
    private Double fleschKincaidGrade;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "indicator_scores", nullable = false)
    private Map<String, Object> indicatorScores = new LinkedHashMap<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private Map<String, Object> features = new LinkedHashMap<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<Map<String, Object>> warnings = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "score_breakdown", nullable = false)
    private List<Map<String, Object>> scoreBreakdown = new ArrayList<>();

    @Column(name = "config_version", nullable = false, length = 40)
    private String configVersion;

    @Column(name = "processing_ms")
    private Integer processingMs;

    protected ClauseAnalysis() {
    }

    public ClauseAnalysis(Clause clause, AnalysisRun analysisRun, Double complexityScore,
                          String complexityCategory, String scoreUnavailableReason, boolean lowConfidence,
                          int sentenceCount, int wordCount, double avgSentenceLength, int difficultWordCount,
                          int legalTermCount, Double fleschReadingEase, Double fleschKincaidGrade,
                          Map<String, Object> indicatorScores, Map<String, Object> features,
                          List<Map<String, Object>> warnings, List<Map<String, Object>> scoreBreakdown,
                          String configVersion, Integer processingMs) {
        this.clause = clause;
        this.analysisRun = analysisRun;
        this.complexityScore = complexityScore;
        this.complexityCategory = complexityCategory;
        this.scoreUnavailableReason = scoreUnavailableReason;
        this.lowConfidence = lowConfidence;
        this.sentenceCount = sentenceCount;
        this.wordCount = wordCount;
        this.avgSentenceLength = avgSentenceLength;
        this.difficultWordCount = difficultWordCount;
        this.legalTermCount = legalTermCount;
        this.fleschReadingEase = fleschReadingEase;
        this.fleschKincaidGrade = fleschKincaidGrade;
        this.indicatorScores = new LinkedHashMap<>(indicatorScores);
        this.features = new LinkedHashMap<>(features);
        this.warnings = new ArrayList<>(warnings);
        this.scoreBreakdown = new ArrayList<>(scoreBreakdown);
        this.configVersion = configVersion;
        this.processingMs = processingMs;
    }

    public UUID getId() {
        return id;
    }

    public Clause getClause() {
        return clause;
    }

    public AnalysisRun getAnalysisRun() {
        return analysisRun;
    }

    public Double getComplexityScore() {
        return complexityScore;
    }

    public String getComplexityCategory() {
        return complexityCategory;
    }

    public String getScoreUnavailableReason() {
        return scoreUnavailableReason;
    }

    public boolean isLowConfidence() {
        return lowConfidence;
    }

    public int getSentenceCount() {
        return sentenceCount;
    }

    public int getWordCount() {
        return wordCount;
    }

    public double getAvgSentenceLength() {
        return avgSentenceLength;
    }

    public int getDifficultWordCount() {
        return difficultWordCount;
    }

    public int getLegalTermCount() {
        return legalTermCount;
    }

    public Double getFleschReadingEase() {
        return fleschReadingEase;
    }

    public Double getFleschKincaidGrade() {
        return fleschKincaidGrade;
    }

    public Map<String, Object> getIndicatorScores() {
        return indicatorScores;
    }

    public Map<String, Object> getFeatures() {
        return features;
    }

    public List<Map<String, Object>> getWarnings() {
        return warnings;
    }

    public List<Map<String, Object>> getScoreBreakdown() {
        return scoreBreakdown;
    }

    public String getConfigVersion() {
        return configVersion;
    }

    public Integer getProcessingMs() {
        return processingMs;
    }
}
