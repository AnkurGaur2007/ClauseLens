package com.clauselens;

import com.clauselens.document.DocumentRecoveryService;
import com.clauselens.support.AbstractIntegrationTest;
import com.clauselens.support.ApiTestClient;
import com.clauselens.support.SampleDocuments;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "correct horse battery";
    private static final String UPLOAD = "/api/documents/upload";

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DocumentRecoveryService recoveryService;

    @Test
    void uploadsPdfAndPersistsPerPageExtraction() {
        ApiTestClient client = register("pdf");
        byte[] pdf = SampleDocuments.pdf(
                "TENANCY AGREEMENT\n\nThe Tenant shall pay the rent on the first day of each month.",
                "INSPECTION\n\nThe Landlord may inspect the property with 24 hours notice.");

        ApiTestClient.ApiResponse upload = client.upload(UPLOAD, "tenancy.pdf", "application/pdf", pdf);

        assertThat(upload.status()).isEqualTo(202);
        String id = upload.jsonString("$.data.id");
        assertThat(id).isNotNull();
        assertThat(upload.jsonString("$.data.contentType")).isEqualTo("application/pdf");
        assertThat(upload.jsonString("$.data.title")).isEqualTo("tenancy");
        assertThat(upload.jsonBoolean("$.data.settled")).isFalse();
        // Storage paths are never exposed by the API.
        assertThat(upload.body()).doesNotContain("storagePath").doesNotContain("files/");

        ApiTestClient.ApiResponse settled = client.awaitProcessing(id, Duration.ofSeconds(45));

        assertThat(settled.jsonString("$.data.processingStatus")).isEqualTo("COMPLETED");
        assertThat(settled.jsonBoolean("$.data.settled")).isTrue();
        assertThat(settled.jsonInt("$.data.pageCount")).isEqualTo(2);
        assertThat(settled.jsonString("$.data.sourceType")).isEqualTo("FILE");

        ApiTestClient.ApiResponse text = client.get("/api/documents/" + id + "/text");

        assertThat(text.status()).isEqualTo(200);
        assertThat(text.jsonString("$.data.text"))
                .contains("TENANCY AGREEMENT")
                .contains("24 hours notice");
        assertThat(text.jsonInt("$.data.pages[0].pageNumber")).isEqualTo(1);
        assertThat(text.jsonInt("$.data.pages[1].pageNumber")).isEqualTo(2);
        assertThat(text.jsonInt("$.data.pages[0].endOffset"))
                .isLessThanOrEqualTo(text.jsonInt("$.data.pages[1].endOffset"));
        assertThat(text.jsonString("$.data.extraction.method")).isEqualTo("pdfbox");
        assertThat(text.jsonInt("$.data.extraction.wordCount")).isGreaterThan(10);
    }

    @Test
    void uploadsDocxAndKeepsParagraphBreaks() {
        ApiTestClient client = register("docx");
        byte[] docx = SampleDocuments.docx(
                "EMPLOYMENT AGREEMENT",
                "1. The Employee shall work 37 hours per week.",
                "2. The Employer may terminate the agreement with one month of notice.");

        ApiTestClient.ApiResponse upload = client.upload(UPLOAD,
                "offer-letter.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                docx);

        assertThat(upload.status()).isEqualTo(202);
        String id = upload.jsonString("$.data.id");
        assertThat(upload.jsonString("$.data.sourceType")).isEqualTo("FILE");

        ApiTestClient.ApiResponse settled = client.awaitProcessing(id, Duration.ofSeconds(45));

        assertThat(settled.jsonString("$.data.processingStatus")).isEqualTo("COMPLETED");

        ApiTestClient.ApiResponse text = client.get("/api/documents/" + id + "/text");
        assertThat(text.jsonString("$.data.text"))
                .contains("EMPLOYMENT AGREEMENT")
                .contains("37 hours per week")
                .contains("\n");
        assertThat(text.jsonString("$.data.extraction.method")).isEqualTo("tika-docx");
    }

    @Test
    void acceptsPastedTextAndExtractsItInThePipeline() {
        ApiTestClient client = register("paste");

        ApiTestClient.ApiResponse created = client.postJson("/api/documents/text", """
                {"title":"Pasted lease","text":"LEASE AGREEMENT\\n\\nThe lessee shall indemnify the lessor.\\n\\nThe deposit is refundable."}""");

        assertThat(created.status()).isEqualTo(202);
        assertThat(created.jsonString("$.data.sourceType")).isEqualTo("PASTED");
        assertThat(created.jsonString("$.data.originalFilename")).isNull();
        String id = created.jsonString("$.data.id");

        ApiTestClient.ApiResponse settled = client.awaitProcessing(id, Duration.ofSeconds(30));

        assertThat(settled.jsonString("$.data.processingStatus")).isEqualTo("COMPLETED");

        ApiTestClient.ApiResponse text = client.get("/api/documents/" + id + "/text");
        assertThat(text.jsonString("$.data.text")).contains("lessee shall indemnify the lessor");
        assertThat(text.jsonString("$.data.extraction.method")).isEqualTo("pasted-text");
    }

    @Test
    void documentsAreIsolatedBetweenUsersOnEveryEndpoint() {
        ApiTestClient owner = register("owner");
        String id = owner.upload(UPLOAD, "private.pdf", "application/pdf",
                SampleDocuments.pdf("PRIVATE AGREEMENT", "Second page")).jsonString("$.data.id");
        owner.awaitProcessing(id, Duration.ofSeconds(45));

        ApiTestClient intruder = register("intruder");

        ApiTestClient.ApiResponse get = intruder.get("/api/documents/" + id);
        assertThat(get.status()).isEqualTo(404);
        assertThat(get.jsonString("$.error.code")).isEqualTo("NOT_FOUND");

        assertThat(intruder.get("/api/documents/" + id + "/text").status()).isEqualTo(404);
        assertThat(intruder.delete("/api/documents/" + id).status()).isEqualTo(404);
        assertThat(intruder.postJson("/api/documents/" + id + "/retry", "{}").status()).isEqualTo(404);
        assertThat(intruder.get("/api/documents").jsonInt("$.meta.page.totalElements")).isZero();
        assertThat(owner.get("/api/documents/" + id).status()).isEqualTo(200);
    }

    @Test
    void rejectsExecutableRenamedAsPdf() {
        ApiTestClient client = register("spoof");

        ApiTestClient.ApiResponse response = client.upload(UPLOAD, "rental-agreement.pdf",
                "application/pdf", SampleDocuments.fakeExecutable());

        assertThat(response.status()).isEqualTo(415);
        assertThat(response.jsonString("$.error.code")).isEqualTo("UNSUPPORTED_FILE_TYPE");
        assertThat(response.body()).contains("Windows executable");
        assertThat(client.get("/api/documents").jsonInt("$.meta.page.totalElements")).isZero();
    }

    @Test
    void rejectsEmptyAndEncryptedFilesWithSpecificMessages() {
        ApiTestClient client = register("bad-files");

        ApiTestClient.ApiResponse empty = client.upload(UPLOAD, "empty.pdf", "application/pdf", new byte[0]);
        assertThat(empty.status()).isEqualTo(422);
        assertThat(empty.jsonString("$.error.code")).isEqualTo("EMPTY_FILE");

        ApiTestClient.ApiResponse encrypted = client.upload(UPLOAD, "locked.pdf",
                "application/pdf", SampleDocuments.encryptedPdf());
        assertThat(encrypted.status()).isEqualTo(422);
        assertThat(encrypted.jsonString("$.error.code")).isEqualTo("ENCRYPTED_DOCUMENT");
    }

    @Test
    void retriesFailedDocumentAndRefusesRetryWhenNotFailed() {
        ApiTestClient client = register("retry");
        String id = client.upload(UPLOAD, "retryable.pdf", "application/pdf",
                SampleDocuments.pdf("RETRY ME", "Second page")).jsonString("$.data.id");
        client.awaitProcessing(id, Duration.ofSeconds(45));

        ApiTestClient.ApiResponse wrongState = client.postJson("/api/documents/" + id + "/retry", "{}");
        assertThat(wrongState.status()).isEqualTo(409);
        assertThat(wrongState.jsonString("$.error.code")).isEqualTo("DOCUMENT_NOT_RETRYABLE");

        jdbc.update("update document set processing_status = 'FAILED', failure_reason = 'Simulated failure', "
                + "completed_at = null where id = ?", UUID.fromString(id));

        ApiTestClient.ApiResponse retried = client.postJson("/api/documents/" + id + "/retry", "{}");
        assertThat(retried.status()).isEqualTo(202);
        assertThat(retried.jsonString("$.data.processingStatus")).isEqualTo("UPLOADED");

        ApiTestClient.ApiResponse settled = client.awaitProcessing(id, Duration.ofSeconds(45));
        assertThat(settled.jsonString("$.data.processingStatus")).isEqualTo("COMPLETED");
        assertThat(settled.jsonString("$.data.failureReason")).isNull();
    }

    @Test
    void startupRecoveryMarksInterruptedDocumentsFailed() {
        ApiTestClient client = register("recovery");
        String id = client.upload(UPLOAD, "interrupted.pdf", "application/pdf",
                SampleDocuments.pdf("INTERRUPTED")).jsonString("$.data.id");
        client.awaitProcessing(id, Duration.ofSeconds(45));

        jdbc.update("update document set processing_status = 'EXTRACTING' where id = ?", UUID.fromString(id));

        recoveryService.recoverInterruptedDocuments();

        ApiTestClient.ApiResponse after = client.get("/api/documents/" + id);
        assertThat(after.jsonString("$.data.processingStatus")).isEqualTo("FAILED");
        assertThat(after.jsonBoolean("$.data.settled")).isTrue();
        assertThat(after.jsonString("$.data.failureReason")).contains("restart");
    }

    @Test
    void deleteRemovesRowsAndStoredFile() throws IOException {
        ApiTestClient client = register("delete");
        String id = client.upload(UPLOAD, "disposable.pdf", "application/pdf",
                SampleDocuments.pdf("DELETE ME", "Second page")).jsonString("$.data.id");
        client.awaitProcessing(id, Duration.ofSeconds(45));

        UUID documentId = UUID.fromString(id);
        assertThat(countRows("document_text", "document_id", documentId)).isEqualTo(1);
        assertThat(countRows("document_page", "document_id", documentId)).isEqualTo(2);
        long filesBefore = countStoredFiles();
        assertThat(filesBefore).isGreaterThan(0);

        ApiTestClient.ApiResponse delete = client.delete("/api/documents/" + id);

        assertThat(delete.status()).isEqualTo(204);
        assertThat(client.get("/api/documents/" + id).status()).isEqualTo(404);
        assertThat(countRows("document", "id", documentId)).isZero();
        assertThat(countRows("document_text", "document_id", documentId)).isZero();
        assertThat(countRows("document_page", "document_id", documentId)).isZero();
        assertThat(countStoredFiles()).isEqualTo(filesBefore - 1);
    }

    @Test
    void listsDocumentsNewestFirstWithSearchAndOneBasedPagination() {
        ApiTestClient client = register("list");
        client.upload(UPLOAD, "alpha-lease.pdf", "application/pdf", SampleDocuments.pdf("ONE"));
        client.upload(UPLOAD, "beta-offer.pdf", "application/pdf", SampleDocuments.pdf("TWO"));

        ApiTestClient.ApiResponse list = client.get("/api/documents?page=1&size=1");

        assertThat(list.status()).isEqualTo(200);
        assertThat(list.jsonInt("$.meta.page.page")).isEqualTo(1);
        assertThat(list.jsonInt("$.meta.page.size")).isEqualTo(1);
        assertThat(list.jsonInt("$.meta.page.totalElements")).isEqualTo(2);
        assertThat(list.jsonInt("$.meta.page.totalPages")).isEqualTo(2);
        assertThat(list.body()).contains("beta-offer");

        ApiTestClient.ApiResponse pageTwo = client.get("/api/documents?page=2&size=1");
        assertThat(pageTwo.jsonInt("$.meta.page.page")).isEqualTo(2);
        assertThat(pageTwo.body()).contains("alpha-lease");

        ApiTestClient.ApiResponse search = client.get("/api/documents?search=alpha");
        assertThat(search.jsonInt("$.meta.page.totalElements")).isEqualTo(1);
        assertThat(search.body()).contains("alpha-lease").doesNotContain("beta-offer");

        ApiTestClient.ApiResponse sortedByTitle = client.get("/api/documents?sort=title&direction=asc");
        assertThat(sortedByTitle.body().indexOf("alpha-lease"))
                .isLessThan(sortedByTitle.body().indexOf("beta-offer"));
    }

    @Test
    void invalidPaginationAndSortAreRejected() {
        ApiTestClient client = register("pagination");

        assertThat(client.get("/api/documents?page=0").jsonString("$.error.code"))
                .isEqualTo("VALIDATION_FAILED");
        assertThat(client.get("/api/documents?page=1&size=101").jsonString("$.error.code"))
                .isEqualTo("VALIDATION_FAILED");
        assertThat(client.get("/api/documents?sort=password").jsonString("$.error.code"))
                .isEqualTo("VALIDATION_FAILED");
        assertThat(client.get("/api/documents?direction=sideways").jsonString("$.error.code"))
                .isEqualTo("VALIDATION_FAILED");
    }

    private ApiTestClient register(String prefix) {
        ApiTestClient client = newClient();
        ApiTestClient.ApiResponse response = client.register("Test User", uniqueEmail(prefix), PASSWORD);
        assertThat(response.status()).isEqualTo(201);
        return client;
    }

    private int countRows(String table, String column, UUID documentId) {
        Integer count = jdbc.queryForObject("select count(*) from " + table + " where " + column + " = ?",
                Integer.class, documentId);
        return count == null ? 0 : count;
    }

    private long countStoredFiles() throws IOException {
        try (var files = Files.list(filesDirectory())) {
            return files.count();
        }
    }
}
