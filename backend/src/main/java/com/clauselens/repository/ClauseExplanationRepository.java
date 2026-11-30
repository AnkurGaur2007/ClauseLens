package com.clauselens.repository;

import com.clauselens.entity.ClauseExplanation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ClauseExplanationRepository extends JpaRepository<ClauseExplanation, UUID> {

    Optional<ClauseExplanation> findFirstByClauseAnalysisIdOrderByCreatedAtDesc(UUID clauseAnalysisId);
}
