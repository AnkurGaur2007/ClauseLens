package com.clauselens.support;

import com.jayway.jsonpath.JsonPath;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Small HTTP client used by integration tests; keeps a manual cookie jar per user and sends the
 * Origin header the CSRF filter expects. Non-browser clients must do the same.
 */
public final class ApiTestClient {

    public static final String SESSION_COOKIE = "cl_session";
    public static final String ALLOWED_ORIGIN = "http://localhost:3000";

    public record ApiResponse(int status, String body, Map<String, String> headers) {

        public String header(String name) {
            return headers.get(name.toLowerCase());
        }

        public String jsonString(String path) {
            return JsonPath.read(body, path);
        }

        public Integer jsonInt(String path) {
            Number value = JsonPath.read(body, path);
            return value == null ? null : value.intValue();
        }

        public Boolean jsonBoolean(String path) {
            return JsonPath.read(body, path);
        }

        public Double jsonNumber(String path) {
            Number value = JsonPath.read(body, path);
            return value == null ? null : value.doubleValue();
        }
    }

    private final String baseUrl;
    private final HttpClient http;
    private final Map<String, String> cookieJar = new LinkedHashMap<>();

    public ApiTestClient(int port) {
        this.baseUrl = "http://localhost:" + port;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public ApiResponse get(String path) {
        return send(HttpRequest.newBuilder(uri(path)).GET());
    }

    public ApiResponse postJson(String path, String json) {
        return postJson(path, json, ALLOWED_ORIGIN);
    }

    public ApiResponse postJson(String path, String json, String origin) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
        if (origin != null) {
            builder.header("Origin", origin);
        }
        return send(builder);
    }

    public ApiResponse upload(String path, String filename, String contentType, byte[] bytes) {
        String boundary = "----clauselens-" + UUID.randomUUID();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        String header = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + filename + "\"\r\n"
                + "Content-Type: " + contentType + "\r\n\r\n";
        body.writeBytes(header.getBytes(StandardCharsets.UTF_8));
        body.writeBytes(bytes);
        body.writeBytes(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
                .header("Origin", ALLOWED_ORIGIN)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()));
        return send(builder);
    }

    public ApiResponse options(String path, String origin) {
        return send(HttpRequest.newBuilder(uri(path))
                .header("Origin", origin)
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "content-type")
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody()));
    }

    public ApiResponse putJson(String path, String json) {
        return send(HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .header("Origin", ALLOWED_ORIGIN)
                .PUT(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8)));
    }

    public ApiResponse delete(String path) {
        return send(HttpRequest.newBuilder(uri(path))
                .header("Origin", ALLOWED_ORIGIN)
                .DELETE());
    }

    public ApiResponse register(String name, String email, String password) {
        return postJson("/api/auth/register", """
                {"name":"%s","email":"%s","password":"%s"}""".formatted(
                jsonEscape(name), jsonEscape(email), jsonEscape(password)));
    }

    public ApiResponse login(String email, String password) {
        return postJson("/api/auth/login", """
                {"email":"%s","password":"%s"}""".formatted(
                jsonEscape(email), jsonEscape(password)));
    }

    public String sessionToken() {
        return cookieJar.get(SESSION_COOKIE);
    }

    /** Polls until the API reports the document as settled (EXTRACTED/COMPLETED/FAILED). */
    public ApiResponse awaitProcessing(String documentId, Duration timeout) {
        Instant deadline = Instant.now().plus(timeout);
        while (Instant.now().isBefore(deadline)) {
            ApiResponse response = get("/api/documents/" + documentId);
            if (response.status() == 200 && Boolean.TRUE.equals(response.jsonBoolean("$.data.settled"))) {
                return response;
            }
            try {
                Thread.sleep(150);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting for processing", ex);
            }
        }
        throw new AssertionError("Document " + documentId + " did not settle in " + timeout);
    }

    private ApiResponse send(HttpRequest.Builder builder) {
        builder.header("Accept", "application/json");
        if (!cookieJar.isEmpty()) {
            StringBuilder cookie = new StringBuilder();
            cookieJar.forEach((name, value) -> {
                if (cookie.length() > 0) {
                    cookie.append("; ");
                }
                cookie.append(name).append('=').append(value);
            });
            builder.header("Cookie", cookie.toString());
        }
        try {
            HttpResponse<String> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            Map<String, String> headers = new LinkedHashMap<>();
            response.headers().map().forEach((name, values) ->
                    headers.put(name.toLowerCase(), String.join(",", values)));
            response.headers().allValues("set-cookie").forEach(this::storeCookies);
            return new ApiResponse(response.statusCode(), response.body(), headers);
        } catch (Exception ex) {
            throw new IllegalStateException("HTTP request failed", ex);
        }
    }

    private void storeCookies(String setCookie) {
        String pair = setCookie.split(";", 2)[0];
        int equals = pair.indexOf('=');
        if (equals <= 0) {
            return;
        }
        String name = pair.substring(0, equals).trim();
        String value = pair.substring(equals + 1).trim();
        String lower = setCookie.toLowerCase();
        if (value.isEmpty() || lower.contains("max-age=0")) {
            cookieJar.remove(name);
        } else {
            cookieJar.put(name, value);
        }
    }

    private URI uri(String path) {
        return URI.create(baseUrl + path);
    }

    public static String jsonEscape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }
}
