package com.clauselens.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

/** The normalised extracted text of a document, persisted once so later stages never re-read files. */
@Entity
@Table(name = "document_text")
public class DocumentText {

    /** Same value as the owning document's id (shared primary key). */
    @Id
    @Column(name = "document_id")
    private UUID documentId;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Column(name = "char_count", nullable = false)
    private int charCount;

    @Column(name = "word_count", nullable = false)
    private int wordCount;

    @Column(name = "extraction_method", nullable = false, length = 40)
    private String extractionMethod;

    @CreationTimestamp
    @Column(name = "extracted_at", nullable = false, updatable = false)
    private Instant extractedAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DocumentText() {
    }

    public DocumentText(UUID documentId, String content, int charCount, int wordCount, String extractionMethod) {
        this.documentId = documentId;
        this.content = content;
        this.charCount = charCount;
        this.wordCount = wordCount;
        this.extractionMethod = extractionMethod;
    }

    public UUID getDocumentId() {
        return documentId;
    }

    public String getContent() {
        return content;
    }

    public int getCharCount() {
        return charCount;
    }

    public int getWordCount() {
        return wordCount;
    }

    public String getExtractionMethod() {
        return extractionMethod;
    }

    public Instant getExtractedAt() {
        return extractedAt;
    }

    public void update(String content, int charCount, int wordCount, String extractionMethod) {
        this.content = content;
        this.charCount = charCount;
        this.wordCount = wordCount;
        this.extractionMethod = extractionMethod;
    }
}
