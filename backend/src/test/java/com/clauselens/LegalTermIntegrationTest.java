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

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class LegalTermIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "correct horse battery";

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private LegalTermRepository termRepository;

    /**
     * The H2 fallback does not run the PostgreSQL Flyway seed; PostgresMigrationTest checks the real
     * 60+ row seed whenever Docker is available. Here a minimal dictionary keeps API tests meaningful.
     */
    @BeforeEach
    void ensureDictionaryRowsOnH2() {
        if (termRepository.count() == 0) {
            termRepository.saveAll(List.of(
                    new LegalTerm("indemnification",
                            "A general meaning that may differ in your specific agreement.",
                            "The supplier accepted indemnification obligations.", "LIABILITY",
                            List.of("indemnify")),
                    new LegalTerm("liability",
                            "A general meaning that may differ in your specific agreement.",
                            "The clause caps liability.", "LIABILITY", List.of()),
                    new LegalTerm("waiver",
                            "A general meaning that may differ in your specific agreement.",
                            "No waiver is effective unless written.", "OBLIGATION", List.of("waive"))));
        }
    }

    @Test
    void seedProvidesTheSearchableDictionary() {
        ApiTestClient client = register("terms");
        ApiTestClient.ApiResponse page = client.get("/api/terms?size=100");

        assertThat(page.status()).isEqualTo(200);
        assertThat(page.jsonInt("$.meta.page.totalElements")).isGreaterThanOrEqualTo(3);
        List<String> terms = JsonPath.read(page.body(), "$.data[*].term");
        assertThat(terms).contains("indemnification", "waiver");

        ApiTestClient.ApiResponse search = client.get("/api/terms?search=indemn&size=100");
        List<String> matches = JsonPath.read(search.body(), "$.data[*].term");
        assertThat(matches).isNotEmpty();
        assertThat(matches).allMatch(term -> term.toLowerCase(Locale.ROOT).contains("indemn"));

        ApiTestClient.ApiResponse category = client.get("/api/terms?category=Liability&size=100");
        List<String> categories = JsonPath.read(category.body(), "$.data[*].category");
        assertThat(categories).isNotEmpty();
        assertThat(categories).allMatch("LIABILITY"::equals);

        List<String> ids = JsonPath.read(page.body(), "$.data[?(@.term=='indemnification')].id");
        String id = ids.get(0);
        ApiTestClient.ApiResponse one = client.get("/api/terms/" + id);
        assertThat(one.status()).isEqualTo(200);
        assertThat(one.jsonString("$.data.plainMeaning")).contains("general meaning");
        assertThat(one.jsonString("$.data.category")).isEqualTo("LIABILITY");
        assertThat((List<String>) JsonPath.read(one.body(), "$.data.aliases")).isNotEmpty();
    }

    @Test
    void onlyAdminsCanEditTheDictionary() {
        String email = uniqueEmail("terms-admin");
        ApiTestClient client = register("terms-admin", email);
        String body = """
                {"term":"test covenant","plainMeaning":"A general meaning that may differ in your specific agreement.",
                 "exampleUsage":"The parties agree to the test covenant.","category":"Obligation",
                 "aliases":["test covenants"]}""";

        assertThat(client.postJson("/api/terms", body).status()).isEqualTo(403);

        jdbc.update("update app_user set role = 'ADMIN' where email = ?", email);
        assertThat(client.login(email, PASSWORD).status()).isEqualTo(200);

        ApiTestClient.ApiResponse created = client.postJson("/api/terms", body);
        assertThat(created.status()).isEqualTo(201);
        assertThat(created.jsonString("$.data.term")).isEqualTo("test covenant");
        String id = created.jsonString("$.data.id");

        ApiTestClient.ApiResponse duplicate = client.postJson("/api/terms", body);
        assertThat(duplicate.status()).isEqualTo(409);
        assertThat(duplicate.body()).contains("TERM_ALREADY_EXISTS");

        ApiTestClient.ApiResponse updated = client.putJson("/api/terms/" + id, """
                {"term":"test covenant","plainMeaning":"Updated general meaning only.","category":"Obligation",
                 "aliases":[]}""");
        assertThat(updated.status()).isEqualTo(200);
        assertThat(updated.jsonString("$.data.plainMeaning")).isEqualTo("Updated general meaning only.");

        assertThat(client.delete("/api/terms/" + id).status()).isEqualTo(204);
        assertThat(client.get("/api/terms/" + id).status()).isEqualTo(404);
    }

    private ApiTestClient register(String prefix) {
        return register(prefix, uniqueEmail(prefix));
    }

    private ApiTestClient register(String prefix, String email) {
        ApiTestClient client = newClient();
        ApiTestClient.ApiResponse response = client.register(prefix, email, PASSWORD);
        assertThat(response.status()).isEqualTo(201);
        return client;
    }
}
