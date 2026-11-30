package com.clauselens.service;

import com.clauselens.dto.ClauseDto;
import com.clauselens.entity.Clause;
import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import com.clauselens.repository.ClauseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ClauseService {

    private final ClauseRepository clauses;
    private final DocumentService documents;

    public ClauseService(ClauseRepository clauses, DocumentService documents) {
        this.clauses = clauses;
        this.documents = documents;
    }

    @Transactional(readOnly = true)
    public List<ClauseDto> listForDocument(UUID userId, UUID documentId) {
        documents.ensureOwned(userId, documentId);
        return clauses.findByDocumentIdOrderBySequenceNumberAsc(documentId).stream()
                .map(ClauseService::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public ClauseDto get(UUID userId, UUID clauseId) {
        return clauses.findByIdAndOwner(clauseId, userId)
                .map(ClauseService::toDto)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Clause not found."));
    }

    private static ClauseDto toDto(Clause clause) {
        return new ClauseDto(
                clause.getId(),
                clause.getDocument().getId(),
                clause.getParent() == null ? null : clause.getParent().getId(),
                clause.getClauseNumber(),
                clause.getHeading(),
                clause.getPageNumber(),
                clause.getSequenceNumber(),
                clause.getStartOffset(),
                clause.getEndOffset(),
                clause.getOriginalText(),
                clause.getClauseType().name(),
                clause.getDepth(),
                List.copyOf(clause.getFlags()));
    }
}
