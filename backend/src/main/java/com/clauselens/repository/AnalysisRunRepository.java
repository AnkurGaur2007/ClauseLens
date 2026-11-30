package com.clauselens.repository;

import com.clauselens.entity.AnalysisRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AnalysisRunRepository extends JpaRepository<AnalysisRun, UUID> {

    Optional<AnalysisRun> findFirstByDocumentIdOrderByStartedAtDesc(UUID documentId);

    List<AnalysisRun> findByDocumentIdOrderByStartedAtDesc(UUID documentId);

    long countByDocumentId(UUID documentId);
}
