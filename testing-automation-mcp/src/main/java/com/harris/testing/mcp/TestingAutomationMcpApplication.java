package com.harris.testing.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.PrintStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * Main entrypoint for the Java Testing Automation MCP Server for LeitnerCards (E:\Harris).
 */
public final class TestingAutomationMcpApplication {

    private static final Logger log = LoggerFactory.getLogger(TestingAutomationMcpApplication.class);
    private static final String SERVER_NAME = "harris-flashcards-test-mcp";
    private static final String SERVER_VERSION = "1.0.0";

    private TestingAutomationMcpApplication() {}

    public static void main(String[] args) {
        PrintStream mcpStdout = System.out;
        System.setOut(System.err);

        McpConfig config = McpConfig.detect();
        ObjectMapper sdkMapper = new ObjectMapper();
        StdioServerTransportProvider transport = new StdioServerTransportProvider(sdkMapper, System.in, mcpStdout);
        McpSyncServer server = createServer(transport, config);

        log.info("Started {} v{} for project root {}", SERVER_NAME, SERVER_VERSION, config.projectRoot());
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutting down {}", SERVER_NAME);
            server.closeGracefully();
        }));
    }

    public static McpSyncServer createServer(StdioServerTransportProvider transport, McpConfig config) {
        ProjectAnalyzerService analyzer = new ProjectAnalyzerService(config);
        ProcessTestRunnerService runner = new ProcessTestRunnerService(config);
        ApiAutomationClient apiClient = new ApiAutomationClient();
        FlashcardsApiE2eRunner e2eRunner = new FlashcardsApiE2eRunner(config, apiClient);
        TestScaffoldGeneratorService scaffoldGenerator = new TestScaffoldGeneratorService();
        LeitnerOracleService leitnerOracle = new LeitnerOracleService();

        List<McpServerFeatures.SyncToolSpecification> tools = List.of(
                tool("analyze_project",
                        "Scan E:\\Harris (backend, frontend, Flyway migrations) and return endpoints, test inventory, and coverage gaps.",
                        schema("""
                                {
                                  "type": "object",
                                  "properties": {
                                    "format": { "type": "string", "enum": ["json", "markdown"], "description": "Output format (default: json)" }
                                  }
                                }
                                """),
                        (exchange, args) -> {
                            String format = ToolSupport.strArg(args, "format", "json");
                            return "markdown".equalsIgnoreCase(format)
                                    ? ToolSupport.okText(analyzer.analyzeAsMarkdown())
                                    : ToolSupport.okJson(analyzer.analyze());
                        }),

                tool("run_backend_tests",
                        "Execute Maven JUnit 5 & Spring Boot MockMvc tests in backend/ and parse Surefire XML reports.",
                        schema("""
                                {
                                  "type": "object",
                                  "properties": {
                                    "testFilter": { "type": "string", "description": "Optional Maven -Dtest filter (e.g. LeitnerSchedulerServiceTest or *ServiceTest)" }
                                  }
                                }
                                """),
                        (exchange, args) -> ToolSupport.okJson(
                                runner.runBackendTests(ToolSupport.strArg(args, "testFilter", "")))),

                tool("run_frontend_tests",
                        "Execute Vitest + React Testing Library suite in frontend/.",
                        schema("""
                                {
                                  "type": "object",
                                  "properties": {
                                    "testFilter": { "type": "string", "description": "Optional Vitest file or test name filter" }
                                  }
                                }
                                """),
                        (exchange, args) -> ToolSupport.okJson(
                                runner.runFrontendTests(ToolSupport.strArg(args, "testFilter", "")))),

                tool("run_all_tests",
                        "Run backend Maven tests, frontend Vitest tests, and optionally live API E2E checks if backend is running.",
                        schema("""
                                {
                                  "type": "object",
                                  "properties": {
                                    "includeLiveApiE2e": { "type": "boolean", "description": "If true, also run API E2E suite when backend is reachable (default: false)" },
                                    "backendUrl": { "type": "string", "description": "Backend base URL (default: http://localhost:8080)" }
                                  }
                                }
                                """),
                        (exchange, args) -> {
                            Map<String, Object> combined = new LinkedHashMap<>();
                            Map<String, Object> backendRes = runner.runBackendTests("");
                            Map<String, Object> frontendRes = runner.runFrontendTests("");
                            combined.put("backend", backendRes);
                            combined.put("frontend", frontendRes);
                            boolean allPassed = Boolean.TRUE.equals(backendRes.get("passed"))
                                    && Boolean.TRUE.equals(frontendRes.get("passed"));
                            if (ToolSupport.boolArg(args, "includeLiveApiE2e", false)) {
                                String baseUrl = ToolSupport.strArg(args, "backendUrl", config.defaultBackendUrl());
                                Map<String, Object> health = apiClient.healthCheck(baseUrl, config.defaultFrontendUrl());
                                @SuppressWarnings("unchecked")
                                Map<String, Object> backendHealth = (Map<String, Object>) health.get("backend");
                                if (Boolean.TRUE.equals(backendHealth.get("reachable"))) {
                                    Map<String, Object> e2e = e2eRunner.runSuite(baseUrl, true);
                                    combined.put("apiE2e", e2e);
                                    allPassed = allPassed && Boolean.TRUE.equals(e2e.get("allPassed"));
                                } else {
                                    combined.put("apiE2e", Map.of("skipped", true, "reason", "Backend not reachable at " + baseUrl));
                                }
                            }
                            combined.put("allPassed", allPassed);
                            return ToolSupport.okJson(combined);
                        }),

                tool("parse_surefire_reports",
                        "Read existing Maven Surefire TEST-*.xml reports in backend/target/surefire-reports without re-running tests.",
                        schema("""
                                { "type": "object", "properties": {} }
                                """),
                        (exchange, args) -> ToolSupport.okJson(runner.parseSurefireReports())),

                tool("api_health_check",
                        "Check reachability and HTTP status of the LeitnerCards backend (/v3/api-docs) and frontend.",
                        schema("""
                                {
                                  "type": "object",
                                  "properties": {
                                    "backendUrl": { "type": "string", "description": "Backend base URL (default: http://localhost:8080)" },
                                    "frontendUrl": { "type": "string", "description": "Frontend base URL (default: http://localhost:5173)" }
                                  }
                                }
                                """),
                        (exchange, args) -> ToolSupport.okJson(apiClient.healthCheck(
                                ToolSupport.strArg(args, "backendUrl", config.defaultBackendUrl()),
                                ToolSupport.strArg(args, "frontendUrl", config.defaultFrontendUrl())))),

                tool("api_authenticate",
                        "Authenticate (or optionally register) a user against /api/auth/login and cache the JWT token for subsequent API calls.",
                        schema("""
                                {
                                  "type": "object",
                                  "required": ["email", "password"],
                                  "properties": {
                                    "baseUrl": { "type": "string", "description": "Backend base URL (default: http://localhost:8080)" },
                                    "email": { "type": "string", "description": "Account email (e.g. learner@flashcards.dev or admin@flashcards.dev)" },
                                    "password": { "type": "string", "description": "Account password" },
                                    "username": { "type": "string", "description": "Optional username if registerIfMissing is true" },
                                    "registerIfMissing": { "type": "boolean", "description": "Register account if login returns 401 (default: false)" }
                                  }
                                }
                                """),
                        (exchange, args) -> ToolSupport.okJson(apiClient.authenticate(
                                ToolSupport.strArg(args, "baseUrl", config.defaultBackendUrl()),
                                ToolSupport.strArg(args, "email", ""),
                                ToolSupport.strArg(args, "password", ""),
                                ToolSupport.strArg(args, "username", ""),
                                ToolSupport.boolArg(args, "registerIfMissing", false)))),

                tool("api_request",
                        "Send an HTTP request (GET/POST/PUT/DELETE/PATCH) to the backend API and assert status/payload.",
                        schema("""
                                {
                                  "type": "object",
                                  "required": ["method", "path"],
                                  "properties": {
                                    "baseUrl": { "type": "string", "description": "Backend base URL (default: http://localhost:8080)" },
                                    "method": { "type": "string", "enum": ["GET", "POST", "PUT", "DELETE", "PATCH"] },
                                    "path": { "type": "string", "description": "API path starting with / (e.g. /api/decks)" },
                                    "jsonBody": { "type": "string", "description": "Optional JSON request payload" },
                                    "authEmail": { "type": "string", "description": "Cached email from api_authenticate" },
                                    "bearerToken": { "type": "string", "description": "Optional explicit JWT bearer token" },
                                    "expectedStatus": { "type": "integer", "description": "Optional expected HTTP status code assertion" }
                                  }
                                }
                                """),
                        (exchange, args) -> ToolSupport.okJson(apiClient.executeRequest(
                                ToolSupport.strArg(args, "baseUrl", config.defaultBackendUrl()),
                                ToolSupport.strArg(args, "method", "GET"),
                                ToolSupport.strArg(args, "path", "/api/decks"),
                                ToolSupport.strArg(args, "jsonBody", null),
                                ToolSupport.strArg(args, "authEmail", null),
                                ToolSupport.strArg(args, "bearerToken", null),
                                ToolSupport.intArg(args, "expectedStatus", null)))),

                tool("api_import_csv_test",
                        "Execute a multipart CSV import test against POST /api/decks/{deckId}/cards/import.",
                        schema("""
                                {
                                  "type": "object",
                                  "required": ["deckId", "csvContent"],
                                  "properties": {
                                    "baseUrl": { "type": "string", "description": "Backend base URL (default: http://localhost:8080)" },
                                    "deckId": { "type": "integer", "description": "Target deck ID" },
                                    "csvContent": { "type": "string", "description": "Raw UTF-8 CSV content" },
                                    "fileName": { "type": "string", "description": "Multipart filename (default: cards.csv)" },
                                    "authEmail": { "type": "string", "description": "Cached email from api_authenticate" },
                                    "bearerToken": { "type": "string", "description": "Optional explicit JWT token" }
                                  }
                                }
                                """),
                        (exchange, args) -> {
                            Long deckId = ToolSupport.longArg(args, "deckId");
                            if (deckId == null) {
                                return ToolSupport.error("deckId is required");
                            }
                            return ToolSupport.okJson(apiClient.importCsv(
                                    ToolSupport.strArg(args, "baseUrl", config.defaultBackendUrl()),
                                    deckId,
                                    ToolSupport.strArg(args, "csvContent", ""),
                                    ToolSupport.strArg(args, "fileName", "cards.csv"),
                                    ToolSupport.strArg(args, "authEmail", null),
                                    ToolSupport.strArg(args, "bearerToken", null)));
                        }),

                tool("run_api_e2e_suite",
                        "Run the full automated 10-step Java API E2E suite (Auth, RBAC, Decks, Validation, CSV, Leitner Study, Stats, Ownership) against a live backend and save a report.",
                        schema("""
                                {
                                  "type": "object",
                                  "properties": {
                                    "baseUrl": { "type": "string", "description": "Backend base URL (default: http://localhost:8080)" },
                                    "cleanup": { "type": "boolean", "description": "Delete created E2E deck after checks (default: true)" }
                                  }
                                }
                                """),
                        (exchange, args) -> ToolSupport.okJson(e2eRunner.runSuite(
                                ToolSupport.strArg(args, "baseUrl", config.defaultBackendUrl()),
                                ToolSupport.boolArg(args, "cleanup", true)))),

                tool("generate_test_scaffold",
                        "Generate a JUnit 5 + MockMvc (backend) or Vitest + Testing Library (frontend) test template tailored to E:\\Harris.",
                        schema("""
                                {
                                  "type": "object",
                                  "required": ["layer", "targetName"],
                                  "properties": {
                                    "layer": { "type": "string", "enum": ["backend", "frontend"], "description": "Test layer" },
                                    "targetName": { "type": "string", "description": "Target class or React component name (e.g. DeckController or StudyPage)" }
                                  }
                                }
                                """),
                        (exchange, args) -> ToolSupport.okJson(scaffoldGenerator.generate(
                                ToolSupport.strArg(args, "layer", "backend"),
                                ToolSupport.strArg(args, "targetName", "Sample")))),

                tool("verify_leitner_schedule",
                        "Compute the exact expected Leitner Box transition (newBox, intervalDays, nextReviewDate, previews) as a test oracle.",
                        schema("""
                                {
                                  "type": "object",
                                  "required": ["currentBox", "rating"],
                                  "properties": {
                                    "currentBox": { "type": "integer", "minimum": 1, "maximum": 4, "description": "Current Leitner box (1..4)" },
                                    "rating": { "type": "string", "enum": ["AGAIN", "GOOD", "EASY"], "description": "Review rating" },
                                    "reviewDate": { "type": "string", "description": "Optional ISO date YYYY-MM-DD (default: today)" }
                                  }
                                }
                                """),
                        (exchange, args) -> {
                            Integer box = ToolSupport.intArg(args, "currentBox", null);
                            if (box == null) {
                                return ToolSupport.error("currentBox (1..4) is required");
                            }
                            return ToolSupport.okJson(leitnerOracle.evaluate(
                                    box,
                                    ToolSupport.strArg(args, "rating", "GOOD"),
                                    ToolSupport.strArg(args, "reviewDate", "")));
                        })
        );

        List<McpServerFeatures.SyncResourceSpecification> resources = List.of(
                new McpServerFeatures.SyncResourceSpecification(
                        new McpSchema.Resource(
                                "flashcards://project/analysis",
                                "Project Architecture & Coverage Analysis",
                                "Detailed architectural analysis of E:\\Harris backend, frontend, and test gaps",
                                "text/markdown",
                                null
                        ),
                        (exchange, req) -> {
                            try {
                                return new McpSchema.ReadResourceResult(List.of(
                                        new McpSchema.TextResourceContents(req.uri(), "text/markdown", analyzer.analyzeAsMarkdown())
                                ));
                            } catch (Exception ex) {
                                return new McpSchema.ReadResourceResult(List.of(
                                        new McpSchema.TextResourceContents(req.uri(), "text/plain", "Analysis error: " + ex.getMessage())
                                ));
                            }
                        }
                ),
                new McpServerFeatures.SyncResourceSpecification(
                        new McpSchema.Resource(
                                "flashcards://api/endpoints",
                                "REST API Endpoints Inventory",
                                "JSON inventory of extracted Spring Boot REST endpoints and seeded credentials",
                                "application/json",
                                null
                        ),
                        (exchange, req) -> {
                            try {
                                String json = ToolSupport.MAPPER.writeValueAsString(analyzer.analyze());
                                return new McpSchema.ReadResourceResult(List.of(
                                        new McpSchema.TextResourceContents(req.uri(), "application/json", json)
                                ));
                            } catch (Exception ex) {
                                return new McpSchema.ReadResourceResult(List.of(
                                        new McpSchema.TextResourceContents(req.uri(), "text/plain", "Error: " + ex.getMessage())
                                ));
                            }
                        }
                ),
                new McpServerFeatures.SyncResourceSpecification(
                        new McpSchema.Resource(
                                "flashcards://reports/latest",
                                "Latest Automated Test Report",
                                "Most recent automated E2E test execution report",
                                "text/markdown",
                                null
                        ),
                        (exchange, req) -> {
                            try {
                                return new McpSchema.ReadResourceResult(List.of(
                                        new McpSchema.TextResourceContents(req.uri(), "text/markdown", e2eRunner.readLatestReport())
                                ));
                            } catch (Exception ex) {
                                return new McpSchema.ReadResourceResult(List.of(
                                        new McpSchema.TextResourceContents(req.uri(), "text/plain", "Report error: " + ex.getMessage())
                                ));
                            }
                        }
                )
        );

        List<McpServerFeatures.SyncPromptSpecification> prompts = List.of(
                new McpServerFeatures.SyncPromptSpecification(
                        new McpSchema.Prompt(
                                "qa-full-regression",
                                "Run a full QA regression across backend, frontend, and live API (if running).",
                                List.of(new McpSchema.PromptArgument("backendUrl", "Optional backend base URL", false))
                        ),
                        (exchange, req) -> {
                            String url = req.arguments() != null && req.arguments().get("backendUrl") != null
                                    ? String.valueOf(req.arguments().get("backendUrl"))
                                    : config.defaultBackendUrl();
                            String msg = """
                                    Execute full regression testing for LeitnerCards (E:\\Harris):
                                    1. Call `analyze_project` to confirm inventory and coverage gaps.
                                    2. Call `run_all_tests` with `includeLiveApiE2e: true` and `backendUrl: "%s"`.
                                    3. Summarize backend Surefire metrics, frontend Vitest results, and live API E2E checks.
                                    """.formatted(url);
                            return new McpSchema.GetPromptResult(
                                    "Full regression QA plan",
                                    List.of(new McpSchema.PromptMessage(McpSchema.Role.USER, new McpSchema.TextContent(msg)))
                            );
                        }
                ),
                new McpServerFeatures.SyncPromptSpecification(
                        new McpSchema.Prompt(
                                "generate-missing-tests",
                                "Identify uncovered pages/controllers and generate test scaffolds.",
                                List.of()
                        ),
                        (exchange, req) -> new McpSchema.GetPromptResult(
                                "Test generation plan",
                                List.of(new McpSchema.PromptMessage(
                                        McpSchema.Role.USER,
                                        new McpSchema.TextContent("""
                                                1. Call `analyze_project` to inspect `coverageGaps`.
                                                2. For each missing controller or frontend page, call `generate_test_scaffold`.
                                                3. Expand assertions for validation errors, ownership isolation (403), and Leitner box transitions using `verify_leitner_schedule`.
                                                """)
                                ))
                        )
                ),
                new McpServerFeatures.SyncPromptSpecification(
                        new McpSchema.Prompt(
                                "verify-leitner-and-security",
                                "Verify Leitner scheduling rules and JWT/RBAC security enforcement.",
                                List.of()
                        ),
                        (exchange, req) -> new McpSchema.GetPromptResult(
                                "Leitner & Security verification",
                                List.of(new McpSchema.PromptMessage(
                                        McpSchema.Role.USER,
                                        new McpSchema.TextContent("""
                                                1. Verify Box 1..4 transitions across AGAIN, GOOD, and EASY via `verify_leitner_schedule`.
                                                2. Run `run_backend_tests` with `testFilter: "LeitnerSchedulerServiceTest,FlashcardsApiIntegrationTest"`.
                                                3. If the server is running (`api_health_check`), verify RBAC (`learner@flashcards.dev` vs `admin@flashcards.dev`) via `run_api_e2e_suite`.
                                                """)
                                ))
                        )
                )
        );

        return McpServer.sync(transport)
                .serverInfo(SERVER_NAME, SERVER_VERSION)
                .capabilities(McpSchema.ServerCapabilities.builder()
                        .tools(true)
                        .resources(false, true)
                        .prompts(true)
                        .logging()
                        .build())
                .instructions("Java Testing Automation MCP Server for the LeitnerCards project (E:\\Harris). "
                        + "Provides codebase analysis, Maven/Vitest test execution, Surefire report parsing, "
                        + "live REST API E2E automation, Leitner oracle checks, and test scaffolding.")
                .tools(tools)
                .resources(resources)
                .prompts(prompts)
                .build();
    }

    private static McpServerFeatures.SyncToolSpecification tool(String name,
                                                              String description,
                                                              String schemaJson,
                                                              ThrowingToolHandler handler) {
        McpSchema.Tool definition = new McpSchema.Tool(name, description, schemaJson);
        BiFunction<io.modelcontextprotocol.server.McpSyncServerExchange, Map<String, Object>, McpSchema.CallToolResult> safeHandler =
                (exchange, args) -> {
                    try {
                        return handler.handle(exchange, args);
                    } catch (Exception ex) {
                        log.error("Tool {} failed", name, ex);
                        return ToolSupport.error(name + " failed: " + ex.getMessage());
                    }
                };
        return new McpServerFeatures.SyncToolSpecification(definition, safeHandler);
    }

    private static String schema(String json) {
        return json.trim();
    }

    @FunctionalInterface
    private interface ThrowingToolHandler {
        McpSchema.CallToolResult handle(io.modelcontextprotocol.server.McpSyncServerExchange exchange,
                                        Map<String, Object> args) throws Exception;
    }
}
