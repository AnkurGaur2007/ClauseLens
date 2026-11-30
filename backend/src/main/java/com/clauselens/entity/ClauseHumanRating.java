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

import java.time.Instant;
import java.util.UUID;

/** A researcher's 1-5 difficulty rating of one clause; one per user per clause. */
@Entity
@Table(name = "clause_human_rating")
public class ClauseHumanRating {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "clause_id", nullable = false)
    private Clause clause;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rater_user_id", nullable = false)
    private AppUser rater;

    @Column(nullable = false)
    private int rating;

    @Column(columnDefinition = "text")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected ClauseHumanRating() {
    }

    public ClauseHumanRating(Clause clause, AppUser rater, int rating, String notes) {
        this.clause = clause;
        this.rater = rater;
        this.rating = rating;
        this.notes = notes;
    }

    public void update(int rating, String notes) {
        this.rating = rating;
        this.notes = notes;
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Clause getClause() {
        return clause;
    }

    public AppUser getRater() {
        return rater;
    }

    public int getRating() {
        return rating;
    }

    public String getNotes() {
        return notes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
