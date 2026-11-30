package com.clauselens;

import com.clauselens.document.SegmentationStage;
import com.clauselens.support.AbstractIntegrationTest;
import com.clauselens.support.ApiTestClient;
import com.clauselens.support.SampleDocuments;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ClauseIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "correct horse battery";
    private static final String UPLOAD = "/api/documents/upload";

    @Autowired
    private SegmentationStage segmentationStage;

    @Test
    void segmentedClausesAreRetrievableWithHierarchyAndOffsets() {
        ApiTestClient client = register("clauses");
        byte[] pdf = SampleDocuments.pdf(
                "TENANCY AGREEMENT\n1. RENT\n1.1 The Tenant shall pay rent.\n"
                        + "(a) on the first day of each month;\n(i) by bank transfer;\n"
                        + "1.2 The Landlord may inspect the Property.");

        String documentId = client.upload(UPLOAD, "clauses.pdf", "application/pdf", pdf).jsonString("$.data.id");
        ApiTestClient.ApiResponse settled = client.awaitProcessing(documentId, Duration.ofSeconds(45));
        assertThat(settled.jsonString("$.data.processingStatus")).isEqualTo("COMPLETED");

        ApiTestClient.ApiResponse response = client.get("/api/documents/" + documentId + "/clauses");

        assertThat(response.status()).isEqualTo(200);
        List<String> numbers = JsonPath.read(response.body(), "$.data[*].clauseNumber");
        // The unnumbered title is a HEADING clause, so its clauseNumber is null.
        assertThat(numbers).containsExactly(null, "1", "1.1", "(a)", "(i)", "1.2").hasSize(6);
        List<String> clauseOne = JsonPath.read(response.body(), "$.data[?(@.clauseNumber=='1')].id");
        List<String> oneOne = JsonPath.read(response.body(), "$.data[?(@.clauseNumber=='1.1')].id");
        List<String> letterA = JsonPath.read(response.body(), "$.data[?(@.clauseNumber=='(a)')].id");
        List<Integer> depths = JsonPath.read(response.body(), "$.data[?(@.clauseNumber=='(a)')].depth");
        List<String> parents = JsonPath.read(response.body(), "$.data[?(@.clauseNumber=='(a)')].parentClauseId");
        assertThat(clauseOne).hasSize(1);
        assertThat(oneOne).hasSize(1);
        assertThat(letterA).hasSize(1);
        assertThat(depths).containsExactly(3);
        assertThat(parents).containsExactly(oneOne.get(0));

        String clauseId = oneOne.get(0);
        ApiTestClient.ApiResponse single = client.get("/api/clauses/" + clauseId);
        assertThat(single.status()).isEqualTo(200);
        assertThat(single.jsonString("$.data.originalText")).isEqualTo("1.1 The Tenant shall pay rent.");
        assertThat(single.jsonString("$.data.clauseType")).isEqualTo("NUMBERED");
        assertThat(single.jsonInt("$.data.pageNumber")).isEqualTo(1);
        assertThat(single.jsonInt("$.data.endOffset") - single.jsonInt("$.data.startOffset"))
                .isEqualTo(single.jsonString("$.data.originalText").length());

        // Re-running segmentation replaces this document's clauses instead of duplicating them.
        segmentationStage.process(UUID.fromString(documentId));
        List<String> afterRerun = JsonPath.read(
                client.get("/api/documents/" + documentId + "/clauses").body(), "$.data[*].clauseNumber");
        assertThat(afterRerun).containsExactlyElementsOf(numbers);
    }

    @Test
    void anotherUserGetsNotFoundForClausesTheyDoNotOwn() {
        ApiTestClient owner = register("owner");
        byte[] pdf = SampleDocuments.pdf("1. First clause.\n1.1 Nested clause.");
        String documentId = owner.upload(UPLOAD, "owned.pdf", "application/pdf", pdf).jsonString("$.data.id");
        owner.awaitProcessing(documentId, Duration.ofSeconds(45));
        String clauseId = JsonPath.read(
                owner.get("/api/documents/" + documentId + "/clauses").body(), "$.data[0].id");

        ApiTestClient stranger = register("stranger");

        assertThat(stranger.get("/api/documents/" + documentId + "/clauses").status()).isEqualTo(404);
        assertThat(stranger.get("/api/clauses/" + clauseId).status()).isEqualTo(404);
    }

    private ApiTestClient register(String prefix) {
        ApiTestClient client = newClient();
        ApiTestClient.ApiResponse response = client.register(prefix, uniqueEmail(prefix), PASSWORD);
        assertThat(response.status()).isEqualTo(201);
        return client;
    }
}
