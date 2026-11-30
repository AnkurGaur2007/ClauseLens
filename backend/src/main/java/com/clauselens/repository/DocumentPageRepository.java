package com.clauselens.repository;

import com.clauselens.entity.DocumentPage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface DocumentPageRepository extends JpaRepository<DocumentPage, UUID> {

    List<DocumentPage> findByDocumentIdOrderByPageNumberAsc(UUID documentId);

    @Modifying(flushAutomatically = true)
    @Query("delete from DocumentPage page where page.document.id = :documentId")
    void deleteByDocumentId(@Param("documentId") UUID documentId);
}
