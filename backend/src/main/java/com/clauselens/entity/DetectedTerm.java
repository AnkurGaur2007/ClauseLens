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

import java.util.UUID;

/** One dictionary hit in a clause; offsets index the clause's originalText. */
@Entity
@Table(name = "detected_term")
public class DetectedTerm {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "clause_analysis_id", nullable = false)
    private ClauseAnalysis clauseAnalysis;

    @Column(nullable = false, length = 200)
    private String term;

    @Column(nullable = false, length = 40)
    private String category;

    @Column(columnDefinition = "text")
    private String definition;

    @Column(name = "start_offset", nullable = false)
    private int startOffset;

    @Column(name = "end_offset", nullable = false)
    private int endOffset;

    protected DetectedTerm() {
    }

    public DetectedTerm(ClauseAnalysis clauseAnalysis, String term, String category, String definition,
                        int startOffset, int endOffset) {
        this.clauseAnalysis = clauseAnalysis;
        this.term = term;
        this.category = category;
        this.definition = definition;
        this.startOffset = startOffset;
        this.endOffset = endOffset;
    }

    public UUID getId() {
        return id;
    }

    public ClauseAnalysis getClauseAnalysis() {
        return clauseAnalysis;
    }

    public String getTerm() {
        return term;
    }

    public String getCategory() {
        return category;
    }

    public String getDefinition() {
        return definition;
    }

    public int getStartOffset() {
        return startOffset;
    }

    public int getEndOffset() {
        return endOffset;
    }
}
