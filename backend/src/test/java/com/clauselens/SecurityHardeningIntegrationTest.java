package com.clauselens;

import com.clauselens.support.AbstractIntegrationTest;
import com.clauselens.support.ApiTestClient;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Adversarial API checks: anonymous access, role escalation, IDOR, malformed identifiers,
 * resource-exhaustion limits and injection-shaped input. These complement the ownership checks in
 * {@link AnalysisIntegrationTest}.
 */
class SecurityHardeningIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "correct horse battery";

    @Test
    void anonymousCallersCannotReadPrivateResourcesButMethodologyIsPublic() {
        ApiTestClient anonymous = newClient();

        for (String path : List.of(
                "/api/documents",
                "/api/documents/00000000-0000-0000-0000-000000000001",
                "/api/documents/00000000-0000-0000-0000-000000000001/summary",
                "/api/dashboard/statistics",
                "/api/terms",
                "/api/research/export?documentId=00000000-0000-0000-0000-000000000001&format=csv")) {
            ApiTestClient.ApiResponse response = anonymous.get(path);
            assertThat(response.status()).as(path).isEqualTo(401);
            assertThat(response.jsonString("$.error.code")).as(path).isEqualTo("AUTH_REQUIRED");
        }

        ApiTestClient.ApiResponse methodology = anonymous.get("/api/methodology");
        assertThat(methodology.status()).isEqualTo(200);
        assertThat(methodology.jsonString("$.data.configVersion")).isEqualTo("1.0.0");
    }

    @Test
    void aNormalUserCannotMutateTheSharedDictionary() {
        ApiTestClient user = register("role-escalation");
        String body = """
                {"term":"manufactured term","plainMeaning":"A test meaning.","category":"GENERAL"}""";

        assertThat(user.get("/api/terms").status()).isEqualTo(200);
        ApiTestClient.ApiResponse created = user.postJson("/api/terms", body);
        assertThat(created.status()).isEqualTo(403);
        assertThat(created.jsonString("$.error.code")).isEqualTo("FORBIDDEN");
        assertThat(user.putJson("/api/terms/00000000-0000-0000-0000-000000000001", body).status())
                .isEqualTo(403);
        assertThat(user.delete("/api/terms/00000000-0000-0000-0000-000000000001").status())
                .isEqualTo(403);
    }

    @Test
    void malformedIdentifiersAndQueriesReturnEnvelopedClientErrors() {
        ApiTestClient user = register("malformed");

        ApiTestClient.ApiResponse badId = user.get("/api/documents/not-a-uuid");
        assertThat(badId.status()).isEqualTo(400);
        assertThat(badId.jsonString("$.error.code")).isEqualTo("VALIDATION_FAILED");

        assertThat(user.get("/api/documents?page=0").status()).isEqualTo(400);
        assertThat(user.get("/api/documents?size=101").status()).isEqualTo(400);
        assertThat(user.get("/api/documents?size=0").status()).isEqualTo(400);
        assertThat(user.get("/api/documents?sort=storagePath").status()).isEqualTo(400);
        assertThat(user.get("/api/documents?direction=sideways").status()).isEqualTo(400);
        assertThat(user.get("/api/terms?size=1000").status()).isEqualTo(400);
        assertThat(user.get("/api/documents/00000000-0000-0000-0000-000000000001")
                .jsonString("$.error.code")).isEqualTo("NOT_FOUND");
    }

    @Test
    void injectionShapedSearchIsTreatedAsLiteralTextAndReturnsNoOtherUsersData() {
        ApiTestClient user = register("injection");
        String injection = "' OR 1=1 --";
        String encoded = URLEncoder.encode(injection, StandardCharsets.UTF_8);

        ApiTestClient.ApiResponse response = user.get("/api/documents?search=" + encoded);

        assertThat(response.status()).isEqualTo(200);
        assertThat((List<?>) JsonPath.read(response.body(), "$.data")).isEmpty();
        assertThat(response.jsonInt("$.meta.page.totalElements")).isZero();
    }

    @Test
    void pastedTextOverTheStoreLimitIsRejectedBeforeAnalysis() {
        ApiTestClient user = register("paste-limit");
        String oversized = "a".repeat(200_001);

        ApiTestClient.ApiResponse response = user.postJson("/api/documents/text",
                "{\"title\":\"too large\",\"text\":\"" + oversized + "\"}");

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.jsonString("$.error.code")).isEqualTo("VALIDATION_FAILED");
        assertThat(response.body()).contains("200,000").contains("\"field\":\"text\"");
    }

    @Test
    void oversizedUploadIsRejectedWithPayloadTooLarge() {
        ApiTestClient user = register("upload-limit");
        byte[] tooLarge = new byte[10 * 1024 * 1024 + 1];

        ApiTestClient.ApiResponse response = user.upload(
                "/api/documents/upload", "large.pdf", "application/pdf", tooLarge);

        assertThat(response.status()).isEqualTo(413);
        assertThat(response.jsonString("$.error.code")).isEqualTo("PAYLOAD_TOO_LARGE");
    }

    @Test
    void anotherUserCannotDeleteRetryOrReadTheDocument() {
        ApiTestClient owner = register("idor-owner");
        String documentId = owner.postJson("/api/documents/text",
                        "{\"title\":\"Private\",\"text\":\"1. The Tenant shall pay the rent on the first day of each month.\"}")
                .jsonString("$.data.id");
        owner.awaitProcessing(documentId, Duration.ofSeconds(60));

        ApiTestClient stranger = register("idor-stranger");
        assertThat(stranger.get("/api/documents/" + documentId).status()).isEqualTo(404);
        assertThat(stranger.get("/api/documents/" + documentId + "/text").status()).isEqualTo(404);
        assertThat(stranger.delete("/api/documents/" + documentId).status()).isEqualTo(404);
        assertThat(stranger.postJson("/api/documents/" + documentId + "/retry", "{}").status())
                .isEqualTo(404);
        assertThat(owner.get("/api/documents/" + documentId).status()).isEqualTo(200);
    }

    @Test
    void loginFailureDoesNotDiscloseWhetherAnAccountExists() {
        ApiTestClient owner = register("enumeration");
        String email = owner.get("/api/auth/me").jsonString("$.data.email");

        ApiTestClient.ApiResponse wrongPassword = newClient().login(email, "wrong password entirely");
        ApiTestClient.ApiResponse unknownAccount = newClient().login(uniqueEmail("nobody"), PASSWORD);

        assertThat(wrongPassword.status()).isEqualTo(401);
        assertThat(unknownAccount.status()).isEqualTo(401);
        assertThat(wrongPassword.jsonString("$.error.code")).isEqualTo("INVALID_CREDENTIALS");
        assertThat(unknownAccount.jsonString("$.error.code")).isEqualTo("INVALID_CREDENTIALS");
        assertThat(wrongPassword.jsonString("$.error.message"))
                .isEqualTo(unknownAccount.jsonString("$.error.message"));
    }

    @Test
    void csvExportNeutralisesSpreadsheetFormulasInDocumentText() {
        ApiTestClient user = register("csv-injection");
        String documentId = user.postJson("/api/documents/text",
                        "{\"title\":\"Formula\",\"text\":\"=SUM(1,1)\"}")
                .jsonString("$.data.id");
        user.awaitProcessing(documentId, Duration.ofSeconds(60));

        ApiTestClient.ApiResponse csv = user.get(
                "/api/research/export?documentId=" + documentId + "&format=csv");

        assertThat(csv.status()).isEqualTo(200);
        assertThat(csv.body()).contains("'=SUM(1,1)").doesNotContain("\"=SUM(1,1)\"");
    }

    @Test
    void sessionCookieIsHttpOnlyAndTheTokenNeverAppearsInTheBody() {
        ApiTestClient client = newClient();
        ApiTestClient.ApiResponse response = client.register(
                "Cookie Tester", uniqueEmail("cookie"), PASSWORD);

        String cookie = response.header("set-cookie");
        assertThat(cookie).contains("cl_session=").contains("HttpOnly").contains("SameSite=Lax")
                .contains("Path=/");
        assertThat(response.body()).doesNotContain("cl_session")
                .doesNotContain(PASSWORD)
                .doesNotContain(client.sessionToken());
    }

    private ApiTestClient register(String prefix) {
        ApiTestClient client = newClient();
        assertThat(client.register(prefix, uniqueEmail(prefix), PASSWORD).status()).isEqualTo(201);
        return client;
    }
}
