package com.harris.testing.mcp;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stateful Java HttpClient wrapper for testing the LeitnerCards REST API.
 */
public final class ApiAutomationClient {

    private final HttpClient httpClient;
    private final Map<String, String> tokenCache = new ConcurrentHashMap<>();

    public ApiAutomationClient() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public Map<String, Object> healthCheck(String backendUrl, String frontendUrl) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("backend", probe(backendUrl + "/v3/api-docs"));
        result.put("frontend", probe(frontendUrl));
        return result;
    }

    public Map<String, Object> authenticate(String baseUrl,
                                            String email,
                                            String password,
                                            String username,
                                            boolean registerIfMissing) throws Exception {
        String loginBody = ToolSupport.MAPPER.writeValueAsString(Map.of("email", email, "password", password));
        HttpCallResult res = rawRequest(baseUrl, "POST", "/api/auth/login", loginBody, null);

        if (res.statusCode() == 401 && registerIfMissing && username != null && !username.isBlank()) {
            String regBody = ToolSupport.MAPPER.writeValueAsString(Map.of(
                    "username", username,
                    "email", email,
                    "password", password
            ));
            res = rawRequest(baseUrl, "POST", "/api/auth/register", regBody, null);
        }

        if (res.statusCode() >= 200 && res.statusCode() < 300 && res.json() != null && res.json().has("token")) {
            String token = res.json().get("token").asText();
            tokenCache.put(email.toLowerCase(), token);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", res.statusCode());
        out.put("authenticated", res.statusCode() >= 200 && res.statusCode() < 300);
        out.put("email", email);
        out.put("body", res.parsedOrRaw());
        return out;
    }

    public Map<String, Object> executeRequest(String baseUrl,
                                              String method,
                                              String path,
                                              String jsonBody,
                                              String authEmail,
                                              String explicitToken,
                                              Integer expectedStatus) throws Exception {
        String token = resolveToken(authEmail, explicitToken);
        HttpCallResult res = rawRequest(baseUrl, method, path, jsonBody, token);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("method", method.toUpperCase());
        out.put("url", normalizeUrl(baseUrl, path));
        out.put("status", res.statusCode());
        out.put("durationMs", res.durationMs());
        if (expectedStatus != null) {
            out.put("expectedStatus", expectedStatus);
            out.put("assertionPassed", res.statusCode() == expectedStatus);
        }
        out.put("body", res.parsedOrRaw());
        return out;
    }

    public Map<String, Object> importCsv(String baseUrl,
                                         long deckId,
                                         String csvContent,
                                         String fileName,
                                         String authEmail,
                                         String explicitToken) throws Exception {
        String token = resolveToken(authEmail, explicitToken);
        String boundary = "----HarrisMcpBoundary" + UUID.randomUUID().toString().replace("-", "");
        String safeFileName = (fileName == null || fileName.isBlank()) ? "cards.csv" : fileName;

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        String partHeader = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + safeFileName + "\"\r\n"
                + "Content-Type: text/csv; charset=UTF-8\r\n\r\n";
        baos.write(partHeader.getBytes(StandardCharsets.UTF_8));
        baos.write(csvContent.getBytes(StandardCharsets.UTF_8));
        baos.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(normalizeUrl(baseUrl, "/api/decks/" + deckId + "/cards/import")))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(baos.toByteArray()));

        if (token != null && !token.isBlank()) {
            builder.header("Authorization", "Bearer " + token);
        }

        long start = System.currentTimeMillis();
        HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        long duration = System.currentTimeMillis() - start;

        HttpCallResult res = toResult(response, duration);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", res.statusCode());
        out.put("durationMs", res.durationMs());
        out.put("body", res.parsedOrRaw());
        return out;
    }

    public HttpCallResult rawRequest(String baseUrl,
                                     String method,
                                     String path,
                                     String jsonBody,
                                     String bearerToken) throws IOException, InterruptedException {
        String upperMethod = method.trim().toUpperCase();
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(normalizeUrl(baseUrl, path)))
                .timeout(Duration.ofSeconds(15));

        if (bearerToken != null && !bearerToken.isBlank()) {
            builder.header("Authorization", "Bearer " + bearerToken);
        }

        HttpRequest.BodyPublisher publisher = (jsonBody == null || jsonBody.isBlank())
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8);

        if (jsonBody != null && !jsonBody.isBlank()) {
            builder.header("Content-Type", "application/json");
        }
        builder.method(upperMethod, publisher);

        long start = System.currentTimeMillis();
        HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        long duration = System.currentTimeMillis() - start;
        return toResult(response, duration);
    }

    public String getCachedToken(String email) {
        return email == null ? null : tokenCache.get(email.toLowerCase());
    }

    private String resolveToken(String authEmail, String explicitToken) {
        if (explicitToken != null && !explicitToken.isBlank()) {
            return explicitToken.trim();
        }
        if (authEmail != null && !authEmail.isBlank()) {
            return tokenCache.get(authEmail.toLowerCase());
        }
        return null;
    }

    private Map<String, Object> probe(String url) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("url", url);
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();
            long start = System.currentTimeMillis();
            HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            info.put("reachable", true);
            info.put("status", res.statusCode());
            info.put("healthy", res.statusCode() >= 200 && res.statusCode() < 400);
            info.put("latencyMs", System.currentTimeMillis() - start);
        } catch (Exception ex) {
            info.put("reachable", false);
            info.put("healthy", false);
            info.put("error", ex.getMessage());
        }
        return info;
    }

    private HttpCallResult toResult(HttpResponse<String> response, long durationMs) {
        String raw = response.body();
        JsonNode json = null;
        if (raw != null && !raw.isBlank()) {
            try {
                json = ToolSupport.MAPPER.readTree(raw);
            } catch (Exception ignored) {
                // Non-JSON response body
            }
        }
        return new HttpCallResult(response.statusCode(), durationMs, raw, json);
    }

    private static String normalizeUrl(String baseUrl, String path) {
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        String suffix = path.startsWith("/") ? path : "/" + path;
        return base + suffix;
    }

    public record HttpCallResult(int statusCode, long durationMs, String rawBody, JsonNode json) {
        public Object parsedOrRaw() {
            return json != null ? json : rawBody;
        }
    }
}
