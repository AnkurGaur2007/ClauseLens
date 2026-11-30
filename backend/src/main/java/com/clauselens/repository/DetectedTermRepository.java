package com.clauselens.repository;

import com.clauselens.entity.DetectedTerm;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DetectedTermRepository extends JpaRepository<DetectedTerm, UUID> {

    List<DetectedTerm> findByClauseAnalysisIdOrderByStartOffsetAsc(UUID clauseAnalysisId);
}
