package com.clauselens.repository;

import com.clauselens.entity.Clause;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClauseRepository extends JpaRepository<Clause, UUID> {

    List<Clause> findByDocumentIdOrderBySequenceNumberAsc(UUID documentId);

    @Query("select c from Clause c join c.document d where c.id = :id and d.user.id = :userId")
    Optional<Clause> findByIdAndOwner(@Param("id") UUID id, @Param("userId") UUID userId);

    /**
     * Breaks parent links first: a single bulk delete of a self-referencing table can remove a
     * parent before its child, which databases with immediate foreign keys reject.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Clause c set c.parent = null where c.document.id = :documentId")
    void clearParentsByDocumentId(@Param("documentId") UUID documentId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Clause c where c.document.id = :documentId")
    void deleteByDocumentId(@Param("documentId") UUID documentId);

    long countByDocumentId(UUID documentId);

    @Query("select count(c) from Clause c join c.document d where d.user.id = :userId")
    long countByDocumentUser(@Param("userId") UUID userId);
}
