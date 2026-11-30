package com.clauselens.repository;

import com.clauselens.entity.ClauseHumanRating;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClauseHumanRatingRepository extends JpaRepository<ClauseHumanRating, UUID> {

    Optional<ClauseHumanRating> findByClauseIdAndRaterId(UUID clauseId, UUID raterId);

    List<ClauseHumanRating> findByClauseId(UUID clauseId);

    List<ClauseHumanRating> findByClauseIdIn(List<UUID> clauseIds);
}
