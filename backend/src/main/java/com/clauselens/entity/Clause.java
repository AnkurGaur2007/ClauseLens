package com.clauselens.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One structural unit of a segmented document. Offsets index the document's normalised text
 * (UTF-16, start-inclusive, end-exclusive). Flags are advisory (for example LONG_CLAUSE) and never
 * cause text to be dropped.
 */
@Entity
@Table(name = "clause")
public class Clause {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    private Document document;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_clause_id")
    private Clause parent;

    @Column(name = "clause_number", length = 60)
    private String clauseNumber;

    @Column(length = 300)
    private String heading;

    @Column(name = "page_number")
    private Integer pageNumber;

    @Column(name = "original_text", nullable = false, columnDefinition = "text")
    private String originalText;

    @Column(name = "sequence_number", nullable = false)
    private int sequenceNumber;

    @Column(name = "start_offset", nullable = false)
    private int startOffset;

    @Column(name = "end_offset", nullable = false)
    private int endOffset;

    @Enumerated(EnumType.STRING)
    @Column(name = "clause_type", nullable = false, length = 20)
    private ClauseType clauseType = ClauseType.UNCLASSIFIED;

    @Column(nullable = false)
    private int depth;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<String> flags = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Clause() {
    }

    public Clause(Document document, Clause parent, String clauseNumber, String heading, Integer pageNumber,
                  String originalText, int sequenceNumber, int startOffset, int endOffset,
                  ClauseType clauseType, int depth, List<String> flags) {
        this.document = document;
        this.parent = parent;
        this.clauseNumber = clauseNumber;
        this.heading = heading;
        this.pageNumber = pageNumber;
        this.originalText = originalText;
        this.sequenceNumber = sequenceNumber;
        this.startOffset = startOffset;
        this.endOffset = endOffset;
        this.clauseType = clauseType;
        this.depth = depth;
        this.flags = flags == null ? new ArrayList<>() : new ArrayList<>(flags);
    }

    public UUID getId() {
        return id;
    }

    public Document getDocument() {
        return document;
    }

    public Clause getParent() {
        return parent;
    }

    public String getClauseNumber() {
        return clauseNumber;
    }

    public String getHeading() {
        return heading;
    }

    public Integer getPageNumber() {
        return pageNumber;
    }

    public String getOriginalText() {
        return originalText;
    }

    public int getSequenceNumber() {
        return sequenceNumber;
    }

    public int getStartOffset() {
        return startOffset;
    }

    public int getEndOffset() {
        return endOffset;
    }

    public ClauseType getClauseType() {
        return clauseType;
    }

    public int getDepth() {
        return depth;
    }

    public List<String> getFlags() {
        return flags;
    }
}
