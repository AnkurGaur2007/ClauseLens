package com.clauselens.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A dictionary entry. Definitions are general meanings, not legal advice. */
@Entity
@Table(name = "legal_term")
public class LegalTerm {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 200)
    private String term;

    @Column(name = "plain_meaning", nullable = false, columnDefinition = "text")
    private String plainMeaning;

    @Column(name = "example_usage", columnDefinition = "text")
    private String exampleUsage;

    @Column(nullable = false, length = 40)
    private String category;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<String> aliases = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected LegalTerm() {
    }

    public LegalTerm(String term, String plainMeaning, String exampleUsage, String category, List<String> aliases) {
        this.term = term;
        this.plainMeaning = plainMeaning;
        this.exampleUsage = exampleUsage;
        this.category = category;
        this.aliases = aliases == null ? new ArrayList<>() : new ArrayList<>(aliases);
    }

    public UUID getId() {
        return id;
    }

    public String getTerm() {
        return term;
    }

    public String getPlainMeaning() {
        return plainMeaning;
    }

    public String getExampleUsage() {
        return exampleUsage;
    }

    public String getCategory() {
        return category;
    }

    public List<String> getAliases() {
        return aliases;
    }

    public void update(String term, String plainMeaning, String exampleUsage, String category, List<String> aliases) {
        this.term = term;
        this.plainMeaning = plainMeaning;
        this.exampleUsage = exampleUsage;
        this.category = category;
        this.aliases = aliases == null ? new ArrayList<>() : new ArrayList<>(aliases);
    }
}
