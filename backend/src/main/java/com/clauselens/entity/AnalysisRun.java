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

import java.time.Instant;
import java.util.UUID;

/** One execution of one analysis method against one document. Old runs are kept for comparison. */
@Entity
@Table(name = "analysis_run")
public class AnalysisRun {

    public enum Status { RUNNING, COMPLETED, FAILED }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    private Document document;

    @Column(name = "config_version", nullable = false, length = 40)
    private String configVersion;

    @Column(name = "method_name", nullable = false, length = 80)
    private String methodName;

    @Column(name = "nlp_backend", length = 40)
    private String nlpBackend;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt = Instant.now();

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "processing_ms")
    private Integer processingMs;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.RUNNING;

    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AnalysisRun() {
    }

    public AnalysisRun(Document document, String configVersion, String methodName, String nlpBackend) {
        this.document = document;
        this.configVersion = configVersion;
        this.methodName = methodName;
        this.nlpBackend = nlpBackend;
        this.startedAt = Instant.now();
    }

    public void complete(int processingMs) {
        this.finishedAt = Instant.now();
        this.processingMs = processingMs;
        this.status = Status.COMPLETED;
    }

    public void fail(String message, int processingMs) {
        this.finishedAt = Instant.now();
        this.processingMs = processingMs;
        this.status = Status.FAILED;
        this.errorMessage = message;
    }

    public UUID getId() {
        return id;
    }

    public Document getDocument() {
        return document;
    }

    public String getConfigVersion() {
        return configVersion;
    }

    public String getMethodName() {
        return methodName;
    }

    public String getNlpBackend() {
        return nlpBackend;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    public Integer getProcessingMs() {
        return processingMs;
    }

    public Status getStatus() {
        return status;
    }

    public String getErrorMessage() {
        return errorMessage;
    }
}
