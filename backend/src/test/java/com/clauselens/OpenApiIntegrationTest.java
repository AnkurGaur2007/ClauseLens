package com.clauselens;

import com.clauselens.support.AbstractIntegrationTest;
import com.clauselens.support.ApiTestClient;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OpenApiIntegrationTest extends AbstractIntegrationTest {

    @Test
    void openApiDocumentDescribesTheApi() {
        ApiTestClient.ApiResponse response = newClient().get("/v3/api-docs");

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.body()).contains("ClauseLens API");
        assertThat(response.body()).contains("/api/documents");
        assertThat(response.body()).contains("/api/auth/login");
    }

    @Test
    void healthEndpointIsPublicAndHealthy() {
        ApiTestClient.ApiResponse response = newClient().get("/actuator/health");

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.body()).contains("\"status\":\"UP\"");
    }
}
