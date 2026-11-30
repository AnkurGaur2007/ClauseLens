package com.clauselens;

import com.clauselens.entity.LegalTerm;
import com.clauselens.repository.LegalTermRepository;
import com.clauselens.support.AbstractIntegrationTest;
import com.clauselens.support.ApiTestClient;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AnalysisIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "correct horse battery";
    private static final String UPLOAD = "/api/documents/upload";
    private static final String DOCX =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private LegalTermRepository dictionary;

    /** The H2 fallback does not run the Flyway seed; give the matcher real entries for these tests. */
    @BeforeEach
    void seedDictionary() {
        if (dictionary.count() == 0) {
            for (String[] entry : new String[][]{
                    {"liability", "Legal responsibility for loss.", "LIABILITY"},
                    {"indemnification", "Covering someone else's loss.", "LIABILITY"},
                    {"termination", "Ending the agreement.", "TERMINATION"},
                    {"breach", "Breaking a term.", "OBLIGATION"},
                    {"waiver", "Giving up a right.", "OBLIGATION"},
                    {"confidentiality", "Keeping information secret.", "GENERAL"},
                    {"assignment", "Transferring rights.", "OBLIGATION"}}) {
                dictionary.save(new LegalTerm(entry[0],
                        entry[1] + " A general meaning that may differ in your specific agreement.",
                        null, entry[2], "indemnification".equals(entry[0])
                                ? List.of("indemnify") : List.of()));
            }
        }
    }

    @Test
    void everySampleAnalysesAndTheControlIsClearlySimpler() throws IOException {
        ApiTestClient client = register("analysis");
        double rental = analyseSample(client, "rental-agreement.docx");
        double employment = analyseSample(client, "employment-contract.docx");
        double software = analyseSample(client, "software-terms.docx");
        double control = analyseSample(client, "plain-language-control.docx");

        System.out.printf("SAMPLE SCORES: rental=%.2f employment=%.2f software=%.2f control=%.2f%n",
                rental, employment, software, control);
        assertThat(control).isLessThan(rental);
        assertThat(control).isLessThan(employment);
        assertThat(control).isLessThan(software);
    }

    @Test
    void analysisIsPersistedReusableAndDeterministic() throws IOException {
        ApiTestClient client = register("determinism");
        String documentId = uploadSample(client, "rental-agreement.docx");
        String clausesJson = client.get("/api/documents/" + documentId + "/clauses").body();
        List<String> clauseIds = JsonPath.read(clausesJson, "$.data[?(@.clauseNumber=='1.2')].id");
        String clauseId = clauseIds.get(0);

        ApiTestClient.ApiResponse first = client.get("/api/clauses/" + clauseId + "/analysis");
        assertThat(first.status()).isEqualTo(200);
        assertThat(first.jsonString("$.data.complexityCategory")).isIn("LOW", "MODERATE", "HIGH");
        assertThat(first.jsonString("$.data.configVersion")).isEqualTo("1.0.0");
        assertThat(first.jsonString("$.data.features.nlpBackend")).isNotNull();
        assertThat((List<?>) JsonPath.read(first.body(), "$.data.scoreBreakdown")).hasSize(5);
        String firstBreakdown = JsonPath.read(first.body(), "$.data.scoreBreakdown").toString();
        String firstScore = String.valueOf(first.jsonNumber("$.data.complexityScore"));

        // Reading again must not recompute; the persisted run is served.
        ApiTestClient.ApiResponse again = client.get("/api/clauses/" + clauseId + "/analysis");
        assertThat(again.jsonString("$.data.analysisRunId")).isEqualTo(first.jsonString("$.data.analysisRunId"));
        assertThat(JsonPath.read(again.body(), "$.data.scoreBreakdown").toString()).isEqualTo(firstBreakdown);

        String oldRun = client.get("/api/documents/" + documentId + "/analysis/latest").jsonString("$.data.id");
        assertThat(client.postJson("/api/documents/" + documentId + "/reanalyze", "{}").status())
                .isEqualTo(202);
        ApiTestClient.ApiResponse latest = client.get("/api/documents/" + documentId + "/analysis/latest");
        assertThat(latest.jsonString("$.data.id")).isNotEqualTo(oldRun);
        assertThat(jdbc.queryForObject("select count(*) from analysis_run where document_id = ?",
                Integer.class, UUID.fromString(documentId))).isEqualTo(2);

        ApiTestClient.ApiResponse second = client.get("/api/clauses/" + clauseId + "/analysis");
        assertThat(JsonPath.read(second.body(), "$.data.scoreBreakdown").toString()).isEqualTo(firstBreakdown);
        assertThat(String.valueOf(second.jsonNumber("$.data.complexityScore")))
                .isEqualTo(firstScore);
        assertThat(second.jsonString("$.data.analysisRunId")).isNotEqualTo(first.jsonString("$.data.analysisRunId"));
    }

    @Test
    void summaryExplanationRatingAndExportWork() throws IOException {
        ApiTestClient client = register("export");
        String documentId = uploadSample(client, "software-terms.docx");

        ApiTestClient.ApiResponse summary = client.get("/api/documents/" + documentId + "/summary");
        assertThat(summary.status()).isEqualTo(200);
        assertThat(summary.jsonInt("$.data.clauseCount")).isGreaterThan(20);
        assertThat(summary.jsonInt("$.data.scoredClauseCount")).isGreaterThan(20);
        assertThat(summary.jsonNumber("$.data.overallComplexity")).isNotNull();
        assertThat(summary.jsonString("$.data.configVersion")).isEqualTo("1.0.0");
        assertThat(summary.jsonString("$.data.methodName")).isEqualTo("rule-based-v1");
        List<String> top = JsonPath.read(summary.body(), "$.data.topClauses[*].clauseId");
        assertThat(top).isNotEmpty();

        List<String> clauseIds = JsonPath.read(
                client.get("/api/documents/" + documentId + "/clauses").body(), "$.data[*].id");
        String clauseId = clauseIds.get(1);
        ApiTestClient.ApiResponse explanation = null;
        for (String candidate : clauseIds) {
            ApiTestClient.ApiResponse current = client.get("/api/clauses/" + candidate + "/explanation");
            assertThat(current.status()).isEqualTo(200);
            if (!JsonPath.read(current.body(), "$.data.keyTerms").toString().equals("[]")) {
                explanation = current;
                clauseId = candidate;
                break;
            }
        }
        assertThat(explanation).isNotNull();
        assertThat(explanation.jsonString("$.data.generatedBy")).isEqualTo("rule-based-v1");
        assertThat(explanation.jsonString("$.data.disclaimer")).contains("not legal advice");
        assertThat((List<?>) JsonPath.read(explanation.body(), "$.data.keyTerms")).isNotEmpty();

        ApiTestClient.ApiResponse rated = client.postJson("/api/clauses/" + clauseId + "/rating",
                "{\"rating\":4,\"notes\":\"Hard to follow but clear enough.\"}");
        assertThat(rated.status()).isEqualTo(200);
        assertThat(rated.jsonInt("$.data.rating")).isEqualTo(4);
        ApiTestClient.ApiResponse rerated = client.postJson("/api/clauses/" + clauseId + "/rating",
                "{\"rating\":2,\"notes\":\"Revised after a second read.\"}");
        assertThat(rerated.jsonInt("$.data.rating")).isEqualTo(2);

        ApiTestClient.ApiResponse csv = client.get(
                "/api/research/export?documentId=" + documentId + "&format=csv");
        assertThat(csv.status()).isEqualTo(200);
        assertThat(csv.header("content-type")).contains("text/csv");
        assertThat(csv.body()).startsWith("clauseId,documentId,clauseNumber,text")
                .contains("configVersion").contains("rule-based-v1");

        ApiTestClient.ApiResponse json = client.get(
                "/api/research/export?documentId=" + documentId + "&format=json");
        assertThat(json.status()).isEqualTo(200);
        assertThat((List<?>) JsonPath.read(json.body(), "$")).isNotEmpty();
        assertThat(json.body()).contains("\"humanRatings\"").contains("\"complexityScore\"");

        ApiTestClient.ApiResponse dashboard = client.get("/api/dashboard/statistics");
        assertThat(dashboard.status()).isEqualTo(200);
        assertThat(dashboard.jsonInt("$.data.documentCount")).isEqualTo(1);
        assertThat(dashboard.jsonInt("$.data.clauseCount")).isGreaterThan(20);

        ApiTestClient.ApiResponse methodology = client.get("/api/methodology");
        assertThat(methodology.jsonString("$.data.configVersion")).isEqualTo("1.0.0");
        assertThat((List<?>) JsonPath.read(methodology.body(), "$.data.indicators")).hasSize(5);
        assertThat((List<?>) JsonPath.read(methodology.body(), "$.data.formulas")).hasSize(4);
    }

    @Test
    void otherUsersCannotReachAnyAnalysisResource() throws IOException {
        ApiTestClient owner = register("owner-analysis");
        String documentId = uploadSample(owner, "plain-language-control.docx");
        String clauseId = JsonPath.read(
                owner.get("/api/documents/" + documentId + "/clauses").body(), "$.data[0].id");
        ApiTestClient stranger = register("stranger-analysis");

        assertThat(stranger.get("/api/documents/" + documentId + "/summary").status()).isEqualTo(404);
        assertThat(stranger.get("/api/clauses/" + clauseId + "/analysis").status()).isEqualTo(404);
        assertThat(stranger.get("/api/clauses/" + clauseId + "/explanation").status()).isEqualTo(404);
        assertThat(stranger.postJson("/api/clauses/" + clauseId + "/rating", "{\"rating\":3}")
                .status()).isEqualTo(404);
        assertThat(stranger.get("/api/research/export?documentId=" + documentId + "&format=csv")
                .status()).isEqualTo(404);
        assertThat(stranger.postJson("/api/documents/" + documentId + "/reanalyze", "{}")
                .status()).isEqualTo(404);
    }

    @Test
    void ratingValidationRejectsOutOfRangeValues() throws IOException {
        ApiTestClient client = register("rating-validation");
        String documentId = uploadSample(client, "plain-language-control.docx");
        String clauseId = JsonPath.read(
                client.get("/api/documents/" + documentId + "/clauses").body(), "$.data[0].id");

        ApiTestClient.ApiResponse invalid = client.postJson("/api/clauses/" + clauseId + "/rating",
                "{\"rating\":9}");
        assertThat(invalid.status()).isEqualTo(400);
        assertThat(invalid.jsonString("$.error.code")).isEqualTo("VALIDATION_FAILED");
        assertThat(client.get("/api/research/export?documentId=" + documentId + "&format=xml").status())
                .isEqualTo(400);
    }

    private double analyseSample(ApiTestClient client, String name) throws IOException {
        String documentId = uploadSample(client, name);
        ApiTestClient.ApiResponse summary = client.get("/api/documents/" + documentId + "/summary");
        assertThat(summary.status()).isEqualTo(200);
        return summary.jsonNumber("$.data.overallComplexity");
    }

    private String uploadSample(ApiTestClient client, String name) throws IOException {
        Path path = Path.of("..", "samples", name);
        if (!Files.exists(path)) {
            path = Path.of("samples", name);
        }
        ApiTestClient.ApiResponse upload = client.upload(UPLOAD, name, DOCX, Files.readAllBytes(path));
        assertThat(upload.status()).isEqualTo(202);
        String documentId = upload.jsonString("$.data.id");
        ApiTestClient.ApiResponse settled = client.awaitProcessing(documentId, Duration.ofSeconds(60));
        assertThat(settled.jsonString("$.data.processingStatus")).isEqualTo("COMPLETED");
        assertThat(settled.jsonString("$.data.failureReason")).isNull();
        return documentId;
    }

    private ApiTestClient register(String prefix) {
        ApiTestClient client = newClient();
        ApiTestClient.ApiResponse response = client.register(prefix, uniqueEmail(prefix), PASSWORD);
        assertThat(response.status()).isEqualTo(201);
        return client;
    }
}
