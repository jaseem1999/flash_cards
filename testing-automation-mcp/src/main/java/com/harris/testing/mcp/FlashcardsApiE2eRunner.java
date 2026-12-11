package com.harris.testing.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.harris.testing.mcp.ApiAutomationClient.HttpCallResult;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Automated Java end-to-end API verification suite targeting a live LeitnerCards backend.
 * Writes Markdown and JSON reports into testing-automation-mcp/reports/.
 */
public final class FlashcardsApiE2eRunner {

    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
            .withZone(ZoneId.systemDefault());

    private final McpConfig config;
    private final ApiAutomationClient client;

    public FlashcardsApiE2eRunner(McpConfig config, ApiAutomationClient client) {
        this.config = config;
        this.client = client;
    }

    public Map<String, Object> runSuite(String baseUrl, boolean cleanup) throws Exception {
        String targetUrl = (baseUrl == null || baseUrl.isBlank()) ? config.defaultBackendUrl() : baseUrl;
        List<Map<String, Object>> steps = new ArrayList<>();
        Long createdDeckId = null;
        String userToken = null;
        String learnerToken = null;

        try {
            // 1. Unauthenticated 401 contract
            HttpCallResult unauth = client.rawRequest(targetUrl, "GET", "/api/decks", null, null);
            boolean s1 = unauth.statusCode() == 401
                    && unauth.json() != null
                    && unauth.json().path("status").asInt() == 401;
            steps.add(step("1. Unauthenticated access returns 401 ApiErrorResponse", s1,
                    "status=" + unauth.statusCode()));

            // 2. Seeded learner login + decks verification
            Map<String, Object> learnerLogin = client.authenticate(
                    targetUrl, "learner@flashcards.dev", "Password123!", null, false);
            boolean s2 = Boolean.TRUE.equals(learnerLogin.get("authenticated"));
            learnerToken = client.getCachedToken("learner@flashcards.dev");
            steps.add(step("2. Seeded USER login (learner@flashcards.dev)", s2,
                    "status=" + learnerLogin.get("status")));

            // 3. RBAC enforcement on /api/admin/overview
            HttpCallResult learnerAdmin = client.rawRequest(targetUrl, "GET", "/api/admin/overview", null, learnerToken);
            Map<String, Object> adminLogin = client.authenticate(
                    targetUrl, "admin@flashcards.dev", "Admin123!", null, false);
            String adminToken = client.getCachedToken("admin@flashcards.dev");
            HttpCallResult adminOverview = client.rawRequest(targetUrl, "GET", "/api/admin/overview", null, adminToken);
            boolean s3 = learnerAdmin.statusCode() == 403
                    && Boolean.TRUE.equals(adminLogin.get("authenticated"))
                    && adminOverview.statusCode() == 200
                    && adminOverview.json() != null
                    && adminOverview.json().has("totalUsers");
            steps.add(step("3. RBAC enforcement (USER=403, ADMIN=200 on /api/admin/overview)", s3,
                    "userStatus=" + learnerAdmin.statusCode() + ", adminStatus=" + adminOverview.statusCode()));

            // 4. Register new test user & check passwordHash is never returned
            String unique = UUID.randomUUID().toString().substring(0, 8);
            String testEmail = "qa_" + unique + "@example.com";
            Map<String, Object> regRes = client.authenticate(
                    targetUrl, testEmail, "Password123!", "qa_" + unique, true);
            userToken = client.getCachedToken(testEmail);
            JsonNode regBody = regRes.get("body") instanceof JsonNode jn ? jn : null;
            boolean s4 = Boolean.TRUE.equals(regRes.get("authenticated"))
                    && regBody != null
                    && !regBody.path("user").has("passwordHash");
            steps.add(step("4. Register new user without leaking passwordHash", s4,
                    "status=" + regRes.get("status") + ", email=" + testEmail));

            // 5. Deck CRUD + Duplicate Conflict 409
            String deckPayload = ToolSupport.MAPPER.writeValueAsString(
                    Map.of("name", "MCP E2E Deck " + unique, "description", "Automated QA deck"));
            HttpCallResult createDeck = client.rawRequest(targetUrl, "POST", "/api/decks", deckPayload, userToken);
            if (createDeck.json() != null && createDeck.json().has("id")) {
                createdDeckId = createDeck.json().get("id").asLong();
            }
            HttpCallResult dupDeck = client.rawRequest(targetUrl, "POST", "/api/decks", deckPayload, userToken);
            boolean s5 = createDeck.statusCode() == 201 && createdDeckId != null && dupDeck.statusCode() == 409;
            steps.add(step("5. Create deck (201) & duplicate name conflict (409)", s5,
                    "deckId=" + createdDeckId + ", dupStatus=" + dupDeck.statusCode()));

            if (createdDeckId != null) {
                // 6. Card validation error returns 400 + fieldErrors
                HttpCallResult badCard = client.rawRequest(
                        targetUrl, "POST", "/api/decks/" + createdDeckId + "/cards",
                        "{\"frontText\":\"\",\"backText\":\"Answer\"}", userToken);
                boolean s6 = badCard.statusCode() == 400
                        && badCard.json() != null
                        && badCard.json().path("fieldErrors").has("frontText");
                steps.add(step("6. Invalid card returns 400 with fieldErrors.frontText", s6,
                        "status=" + badCard.statusCode()));

                // 7. Multipart CSV import (2 valid, 1 invalid)
                String csv = "front,back,tags\nMCP Q1,MCP A1,mcp\nMCP Q2,MCP A2,leitner\nInvalidSingleColumn\n";
                Map<String, Object> csvRes = client.importCsv(
                        targetUrl, createdDeckId, csv, "mcp-e2e.csv", null, userToken);
                JsonNode csvJson = csvRes.get("body") instanceof JsonNode jn ? jn : null;
                boolean s7 = Integer.valueOf(200).equals(csvRes.get("status"))
                        && csvJson != null
                        && csvJson.path("importedCount").asInt() == 2
                        && csvJson.path("skippedCount").asInt() == 1;
                steps.add(step("7. Multipart CSV import reports 2 imported, 1 skipped", s7,
                        "body=" + csvJson));

                // 8. Fetch due study cards and verify EASY transition (Box 1 -> Box 3, 7 days)
                HttpCallResult dueRes = client.rawRequest(
                        targetUrl, "GET", "/api/decks/" + createdDeckId + "/study/due", null, userToken);
                long firstCardId = dueRes.json() != null && dueRes.json().path("content").size() > 0
                        ? dueRes.json().path("content").get(0).path("id").asLong()
                        : -1L;
                HttpCallResult reviewRes = firstCardId > 0
                        ? client.rawRequest(targetUrl, "POST", "/api/cards/" + firstCardId + "/review",
                        "{\"rating\":\"EASY\"}", userToken)
                        : new HttpCallResult(0, 0, "No card", null);
                boolean s8 = dueRes.statusCode() == 200
                        && reviewRes.statusCode() == 200
                        && reviewRes.json() != null
                        && reviewRes.json().path("previousBox").asInt() == 1
                        && reviewRes.json().path("newBox").asInt() == 3
                        && reviewRes.json().path("intervalDays").asInt() == 7
                        && reviewRes.json().path("remainingDueToday").asInt() == 1;
                steps.add(step("8. Study queue + EASY review advances Box 1 -> Box 3 (7d)", s8,
                        "cardId=" + firstCardId + ", review=" + reviewRes.rawBody()));

                // 9. Stats verification
                HttpCallResult statsRes = client.rawRequest(targetUrl, "GET", "/api/stats", null, userToken);
                boolean s9 = statsRes.statusCode() == 200
                        && statsRes.json() != null
                        && statsRes.json().path("totalReviews").asInt() == 1
                        && statsRes.json().path("overallAccuracyPercent").asDouble() == 100.0
                        && statsRes.json().path("totalCards").asInt() == 2
                        && statsRes.json().path("dueTodayCards").asInt() == 1
                        && statsRes.json().path("currentStreakDays").asInt() >= 1;
                steps.add(step("9. Stats aggregation reflects review, accuracy=100%, streak>=1", s9,
                        "status=" + statsRes.statusCode()));

                // 10. Cross-user ownership enforcement (403)
                HttpCallResult crossUser = client.rawRequest(
                        targetUrl, "GET", "/api/decks/" + createdDeckId, null, learnerToken);
                boolean s10 = crossUser.statusCode() == 403;
                steps.add(step("10. Cross-user deck access rejected with 403 Forbidden", s10,
                        "status=" + crossUser.statusCode()));
            }
        } finally {
            if (cleanup && createdDeckId != null && userToken != null) {
                HttpCallResult del = client.rawRequest(
                        targetUrl, "DELETE", "/api/decks/" + createdDeckId, null, userToken);
                steps.add(step("11. Cleanup E2E test deck (204 No Content)", del.statusCode() == 204,
                        "status=" + del.statusCode()));
            }
        }

        long passedCount = steps.stream().filter(s -> Boolean.TRUE.equals(s.get("passed"))).count();
        boolean allPassed = passedCount == steps.size();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("timestamp", Instant.now().toString());
        summary.put("targetBaseUrl", targetUrl);
        summary.put("totalChecks", steps.size());
        summary.put("passedChecks", passedCount);
        summary.put("failedChecks", steps.size() - passedCount);
        summary.put("allPassed", allPassed);
        summary.put("checks", steps);

        Path reportPath = writeReports(summary);
        summary.put("reportPath", reportPath.toString());
        return summary;
    }

    public String readLatestReport() throws IOException {
        Path latest = config.reportsDir().resolve("latest-report.md");
        if (!Files.exists(latest)) {
            return "No E2E or automated test reports generated yet in " + config.reportsDir();
        }
        return Files.readString(latest, StandardCharsets.UTF_8);
    }

    private Path writeReports(Map<String, Object> summary) throws IOException {
        Files.createDirectories(config.reportsDir());
        String ts = FILE_TS.format(Instant.now());
        Path jsonPath = config.reportsDir().resolve("e2e-report-" + ts + ".json");
        Path latestMd = config.reportsDir().resolve("latest-report.md");

        Files.writeString(jsonPath, ToolSupport.MAPPER.writeValueAsString(summary), StandardCharsets.UTF_8);

        StringBuilder md = new StringBuilder();
        md.append("# LeitnerCards Automated API E2E Report\n\n");
        md.append("- **Timestamp:** ").append(summary.get("timestamp")).append("\n");
        md.append("- **Target Base URL:** `").append(summary.get("targetBaseUrl")).append("`\n");
        md.append("- **Result:** ").append(Boolean.TRUE.equals(summary.get("allPassed")) ? "PASSED" : "FAILED")
                .append(" (").append(summary.get("passedChecks")).append("/").append(summary.get("totalChecks")).append(")\n\n");
        md.append("| Check | Status | Details |\n");
        md.append("| --- | --- | --- |\n");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> checks = (List<Map<String, Object>>) summary.get("checks");
        for (Map<String, Object> c : checks) {
            md.append("| ").append(c.get("name"))
                    .append(" | ").append(Boolean.TRUE.equals(c.get("passed")) ? "PASS" : "FAIL")
                    .append(" | `").append(String.valueOf(c.get("details")).replace("|", "\\|")).append("` |\n");
        }
        Files.writeString(latestMd, md.toString(), StandardCharsets.UTF_8);
        return latestMd;
    }

    private Map<String, Object> step(String name, boolean passed, String details) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", name);
        map.put("passed", passed);
        map.put("details", details);
        return map;
    }
}
