package com.clauselens.repository;

import com.clauselens.entity.ClauseAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClauseAnalysisRepository extends JpaRepository<ClauseAnalysis, UUID> {

    List<ClauseAnalysis> findByAnalysisRunIdOrderByClauseSequenceNumberAsc(UUID analysisRunId);

    Optional<ClauseAnalysis> findFirstByClauseIdOrderByAnalysisRunStartedAtDesc(UUID clauseId);

    @Query("""
            select avg(a.complexityScore) from ClauseAnalysis a
            join a.clause c join c.document d
            where d.user.id = :userId and a.complexityScore is not null
            """)
    Double averageForUser(@Param("userId") UUID userId);

    @Query("""
            select count(a) from ClauseAnalysis a
            join a.clause c join c.document d
            where d.user.id = :userId and a.complexityScore is not null
            """)
    long scoredClausesForUser(@Param("userId") UUID userId);

    @Query("""
            select a.complexityCategory, count(a) from ClauseAnalysis a
            join a.clause c join c.document d
            where d.user.id = :userId and a.complexityCategory is not null
            group by a.complexityCategory
            """)
    List<Object[]> distributionForUser(@Param("userId") UUID userId);

    @Query("""
            select a from ClauseAnalysis a
            join a.clause c join c.document d
            where d.user.id = :userId and a.complexityScore is not null
            order by a.complexityScore desc
            """)
    List<ClauseAnalysis> hardestForUser(@Param("userId") UUID userId, org.springframework.data.domain.Pageable pageable);
}
