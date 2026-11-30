package com.clauselens.repository;

import com.clauselens.entity.AppUser;
import com.clauselens.entity.Document;
import com.clauselens.entity.ProcessingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DocumentRepository extends JpaRepository<Document, UUID> {

    Page<Document> findByUser(AppUser user, Pageable pageable);

    Page<Document> findByUserAndTitleContainingIgnoreCase(AppUser user, String title, Pageable pageable);

    Optional<Document> findByIdAndUser(UUID id, AppUser user);

    List<Document> findByProcessingStatusIn(Collection<ProcessingStatus> statuses);

    long countByUser(AppUser user);
}
