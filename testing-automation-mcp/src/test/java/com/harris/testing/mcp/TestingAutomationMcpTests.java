package com.harris.testing.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TestingAutomationMcpTests {

    @Test
    void leitnerOracleVerifiesAllBoxTransitionsAndRejectsInvalidBox() {
        LeitnerOracleService oracle = new LeitnerOracleService();

        Map<String, Object> box1Good = oracle.evaluate(1, "GOOD", "2026-12-11");
        assertThat(box1Good.get("newBox")).isEqualTo(2);
        assertThat(box1Good.get("intervalDays")).isEqualTo(3);
        assertThat(box1Good.get("nextReviewDate")).isEqualTo("2026-12-14");

        Map<String, Object> box1Easy = oracle.evaluate(1, "EASY", "2026-12-11");
        assertThat(box1Easy.get("newBox")).isEqualTo(3);
        assertThat(box1Easy.get("intervalDays")).isEqualTo(7);

        Map<String, Object> box4Again = oracle.evaluate(4, "AGAIN", "2026-12-11");
        assertThat(box4Again.get("newBox")).isEqualTo(1);
        assertThat(box4Again.get("intervalDays")).isEqualTo(1);

        Map<String, Object> box4Easy = oracle.evaluate(4, "EASY", "2026-12-11");
        assertThat(box4Easy.get("newBox")).isEqualTo(4);
        assertThat(box4Easy.get("intervalDays")).isEqualTo(14);

        assertThatThrownBy(() -> oracle.evaluate(5, "GOOD", "2026-12-11"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void projectAnalyzerDetectsEndpointsAndCoverageGaps() throws Exception {
        McpConfig config = McpConfig.detect();
        ProjectAnalyzerService analyzer = new ProjectAnalyzerService(config);

        Map<String, Object> analysis = analyzer.analyze();
        assertThat(analysis.get("projectName")).isEqualTo("LeitnerCards (Flashcards with Spaced Repetition)");

        @SuppressWarnings("unchecked")
        Map<String, Object> backend = (Map<String, Object>) analysis.get("backend");
        @SuppressWarnings("unchecked")
        List<Map<String, String>> endpoints = (List<Map<String, String>>) backend.get("endpoints");
        assertThat(endpoints).hasSizeGreaterThanOrEqualTo(15);
        assertThat(endpoints)
                .anySatisfy(ep -> {
                    assertThat(ep.get("method")).isEqualTo("POST");
                    assertThat(ep.get("path")).isEqualTo("/api/auth/login");
                });

        @SuppressWarnings("unchecked")
        List<String> gaps = (List<String>) analysis.get("coverageGaps");
        assertThat(gaps).isNotEmpty();
    }

    @Test
    void surefireReportParserReadsExistingBackendReports() throws Exception {
        McpConfig config = McpConfig.detect();
        ProcessTestRunnerService runner = new ProcessTestRunnerService(config);

        Map<String, Object> reports = runner.parseSurefireReports();
        assertThat(reports.get("found")).isEqualTo(true);
        assertThat((Integer) reports.get("totalTests")).isGreaterThanOrEqualTo(30);
        assertThat(reports.get("failures")).isEqualTo(0);
        assertThat(reports.get("errors")).isEqualTo(0);
    }

    @Test
    void testScaffoldGeneratorBuildsBackendAndFrontendTemplates() {
        TestScaffoldGeneratorService generator = new TestScaffoldGeneratorService();

        Map<String, Object> backend = generator.generate("backend", "AdminController");
        assertThat(backend.get("suggestedPath")).isEqualTo("backend/src/test/java/com/harris/flashcards/AdminControllerTest.java");
        assertThat(String.valueOf(backend.get("code"))).contains("MockMvc").contains("AdminControllerTest");

        Map<String, Object> frontend = generator.generate("frontend", "StudyPage");
        assertThat(frontend.get("suggestedPath")).isEqualTo("frontend/src/pages/StudyPage.test.jsx");
        assertThat(String.valueOf(frontend.get("code"))).contains("StudyPage").contains("@testing-library/react");
    }

    @Test
    void mcpStdioServerCompletesInitializeAndListsAllTools() throws Exception {
        PipedOutputStream clientToServer = new PipedOutputStream();
        PipedInputStream serverIn = new PipedInputStream(clientToServer);
        ByteArrayOutputStream serverOut = new ByteArrayOutputStream();

        StdioServerTransportProvider transport = new StdioServerTransportProvider(
                new ObjectMapper(), serverIn, new PrintStream(serverOut, true, StandardCharsets.UTF_8));
        McpSyncServer server = TestingAutomationMcpApplication.createServer(transport, McpConfig.detect());

        try {
            String initReq = """
                    {"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2024-11-05","capabilities":{},"clientInfo":{"name":"junit-test","version":"1.0"}}}
                    {"jsonrpc":"2.0","method":"notifications/initialized"}
                    {"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}
                    """;
            clientToServer.write(initReq.getBytes(StandardCharsets.UTF_8));
            clientToServer.flush();

            long deadline = System.currentTimeMillis() + 5000;
            while (System.currentTimeMillis() < deadline) {
                String current = serverOut.toString(StandardCharsets.UTF_8);
                if (current.contains("\"id\":2")) {
                    break;
                }
                Thread.sleep(50);
            }

            String output = serverOut.toString(StandardCharsets.UTF_8);
            String[] lines = output.trim().split("\\R");
            assertThat(lines.length).isGreaterThanOrEqualTo(2);

            ObjectMapper mapper = new ObjectMapper();
            JsonNode initRes = mapper.readTree(lines[0]);
            assertThat(initRes.path("result").path("serverInfo").path("name").asText())
                    .isEqualTo("harris-flashcards-test-mcp");

            JsonNode listRes = mapper.readTree(lines[1]);
            assertThat(listRes.path("result").path("tools").size()).isEqualTo(12);
        } finally {
            clientToServer.close();
            server.closeGracefully();
        }
    }
}
