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
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Generated plain-language interpretation plus its preservation-check outcome. */
@Entity
@Table(name = "clause_explanation")
public class ClauseExplanation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "clause_analysis_id", nullable = false)
    private ClauseAnalysis clauseAnalysis;

    @Column(name = "simplified_text", columnDefinition = "text")
    private String simplifiedText;

    @Column(nullable = false, columnDefinition = "text")
    private String explanation;

    @Column(name = "generated_by", nullable = false, length = 80)
    private String generatedBy;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "preservation_check")
    private Map<String, Object> preservationCheck = new LinkedHashMap<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ClauseExplanation() {
    }

    public ClauseExplanation(ClauseAnalysis clauseAnalysis, String simplifiedText, String explanation,
                             String generatedBy, Map<String, Object> preservationCheck) {
        this.clauseAnalysis = clauseAnalysis;
        this.simplifiedText = simplifiedText;
        this.explanation = explanation;
        this.generatedBy = generatedBy;
        this.preservationCheck = new LinkedHashMap<>(preservationCheck);
    }

    public UUID getId() {
        return id;
    }

    public ClauseAnalysis getClauseAnalysis() {
        return clauseAnalysis;
    }

    public String getSimplifiedText() {
        return simplifiedText;
    }

    public String getExplanation() {
        return explanation;
    }

    public String getGeneratedBy() {
        return generatedBy;
    }

    public Map<String, Object> getPreservationCheck() {
        return preservationCheck;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
