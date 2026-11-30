package com.clauselens.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Removes analysis data in dependency order. The production migrations declare ON DELETE CASCADE,
 * but the H2 test schema does not, and a self-referencing bulk delete needs the children gone first.
 * Callers run inside a transaction.
 */
@Component
public class AnalysisCleanup {

    @PersistenceContext
    private EntityManager entityManager;

    public void deleteForDocument(UUID documentId) {
        execute("delete from clause_human_rating where clause_id in "
                + "(select id from clause where document_id = :documentId)", documentId);
        String analysisIds = "(select ca.id from clause_analysis ca join analysis_run r "
                + "on r.id = ca.analysis_run_id where r.document_id = :documentId)";
        execute("delete from clause_explanation where clause_analysis_id in " + analysisIds, documentId);
        execute("delete from detected_term where clause_analysis_id in " + analysisIds, documentId);
        execute("delete from clause_analysis where analysis_run_id in "
                + "(select id from analysis_run where document_id = :documentId)", documentId);
        execute("delete from analysis_run where document_id = :documentId", documentId);
    }

    private void execute(String sql, UUID documentId) {
        entityManager.createNativeQuery(sql)
                .setParameter("documentId", documentId)
                .executeUpdate();
    }
}
