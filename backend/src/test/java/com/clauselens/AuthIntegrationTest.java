package com.clauselens;

import com.clauselens.support.AbstractIntegrationTest;
import com.clauselens.support.ApiTestClient;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AuthIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "correct horse battery";

    @Test
    void registrationCreatesSessionCookiesAndReturnsUser() {
        ApiTestClient client = newClient();
        String email = uniqueEmail("register");

        ApiTestClient.ApiResponse response = client.register("Ada Lovelace", email, PASSWORD);

        assertThat(response.status()).isEqualTo(201);
        assertThat(response.jsonString("$.data.email")).isEqualTo(email);
        assertThat(response.jsonString("$.data.name")).isEqualTo("Ada Lovelace");
        assertThat(response.jsonString("$.error")).isNull();
        assertThat(response.jsonString("$.meta.requestId")).isNotBlank();
        assertThat(response.jsonString("$.data.role")).isEqualTo("USER");
        assertThat(client.sessionToken()).isNotBlank();
        assertThat(response.header("set-cookie")).contains("cl_session=").contains("HttpOnly");

        ApiTestClient.ApiResponse me = client.get("/api/auth/me");
        assertThat(me.status()).isEqualTo(200);
        assertThat(me.jsonString("$.data.email")).isEqualTo(email);
    }

    @Test
    void logoutClearsSessionAndLoginRestoresIt() {
        ApiTestClient client = newClient();
        String email = uniqueEmail("login");
        assertThat(client.register("Grace Hopper", email, PASSWORD).status()).isEqualTo(201);

        ApiTestClient.ApiResponse logout = client.postJson("/api/auth/logout", "{}");
        assertThat(logout.status()).isEqualTo(204);
        assertThat(client.sessionToken()).isNull();
        assertThat(client.get("/api/auth/me").status()).isEqualTo(401);

        ApiTestClient.ApiResponse wrongPassword = client.login(email, "not-the-password");
        assertThat(wrongPassword.status()).isEqualTo(401);
        assertThat(wrongPassword.jsonString("$.error.code")).isEqualTo("INVALID_CREDENTIALS");

        ApiTestClient.ApiResponse login = client.login(email, PASSWORD);
        assertThat(login.status()).isEqualTo(200);
        assertThat(login.jsonString("$.data.email")).isEqualTo(email);
        assertThat(client.get("/api/auth/me").jsonString("$.data.name")).isEqualTo("Grace Hopper");
    }

    @Test
    void rejectsDuplicateEmail() {
        ApiTestClient client = newClient();
        String email = uniqueEmail("duplicate");
        assertThat(client.register("First User", email, PASSWORD).status()).isEqualTo(201);

        ApiTestClient.ApiResponse second = newClient().register("Second User", email, PASSWORD);

        assertThat(second.status()).isEqualTo(409);
        assertThat(second.jsonString("$.error.code")).isEqualTo("EMAIL_ALREADY_REGISTERED");
    }

    @Test
    void validatesRegistrationInput() {
        ApiTestClient.ApiResponse response = newClient().postJson("/api/auth/register",
                """
                        {"name":"","email":"not-an-email","password":"short"}""");

        assertThat(response.status()).isEqualTo(400);
        assertThat(response.jsonString("$.error.code")).isEqualTo("VALIDATION_FAILED");
        assertThat(response.body()).contains("\"fields\"");
    }

    @Test
    void stateChangingRequestFromAnotherOriginIsRejected() {
        ApiTestClient client = newClient();
        assertThat(client.register("CSRF Tester", uniqueEmail("csrf"), PASSWORD).status()).isEqualTo(201);

        ApiTestClient.ApiResponse crossSite = client.postJson("/api/auth/logout", "{}", "http://evil.example");

        assertThat(crossSite.status()).isEqualTo(403);
        assertThat(crossSite.jsonString("$.error.code")).isEqualTo("CSRF_ORIGIN_REJECTED");
        assertThat(client.get("/api/auth/me").status()).isEqualTo(200);

        ApiTestClient.ApiResponse missingOrigin = client.postJson("/api/auth/logout", "{}", null);
        assertThat(missingOrigin.status()).isEqualTo(403);
        assertThat(missingOrigin.jsonString("$.error.code")).isEqualTo("CSRF_ORIGIN_REJECTED");
    }

    @Test
    void repeatedFailedLoginsAreRateLimited() {
        ApiTestClient owner = newClient();
        String email = uniqueEmail("ratelimit");
        assertThat(owner.register("Rate Tester", email, PASSWORD).status()).isEqualTo(201);

        for (int attempt = 0; attempt < 8; attempt++) {
            ApiTestClient.ApiResponse failed = newClient().login(email, "definitely-wrong");
            assertThat(failed.status()).isEqualTo(401);
        }

        ApiTestClient.ApiResponse blocked = newClient().login(email, PASSWORD);

        assertThat(blocked.status()).isEqualTo(429);
        assertThat(blocked.jsonString("$.error.code")).isEqualTo("RATE_LIMITED");
        assertThat(blocked.jsonInt("$.error.details.retryAfterSeconds")).isPositive();
    }

    @Test
    void corsAllowsOnlyTheConfiguredFrontendOrigin() {
        ApiTestClient client = newClient();

        ApiTestClient.ApiResponse allowed = client.options("/api/documents", "http://localhost:3000");
        assertThat(allowed.status()).isEqualTo(200);
        assertThat(allowed.header("access-control-allow-origin")).isEqualTo("http://localhost:3000");
        assertThat(allowed.header("access-control-allow-credentials")).isEqualTo("true");

        ApiTestClient.ApiResponse rejected = client.options("/api/documents", "http://evil.example");
        assertThat(rejected.status()).isEqualTo(403);
    }

    @Test
    void unauthenticatedRequestsGetTheErrorEnvelope() {
        ApiTestClient.ApiResponse response = newClient().get("/api/documents");

        assertThat(response.status()).isEqualTo(401);
        assertThat(response.jsonString("$.error.code")).isEqualTo("AUTH_REQUIRED");
        assertThat(response.jsonString("$.data")).isNull();
    }
}
