package com.harris.testing.mcp;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Runs backend Maven tests and frontend Vitest tests, and parses Surefire XML reports.
 */
public final class ProcessTestRunnerService {

    private static final Pattern VITEST_FILES = Pattern.compile("Test Files\\s+([^\\r\\n]+)");
    private static final Pattern VITEST_TESTS = Pattern.compile("Tests\\s+([^\\r\\n]+)");
    private static final int DEFAULT_TIMEOUT_SECONDS = 180;

    private final McpConfig config;

    public ProcessTestRunnerService(McpConfig config) {
        this.config = config;
    }

    public Map<String, Object> runBackendTests(String testFilter) throws Exception {
        List<String> cmd = new ArrayList<>();
        cmd.add(config.mavenCommand());
        cmd.add("test");
        if (testFilter != null && !testFilter.isBlank()) {
            cmd.add("-Dtest=" + testFilter.trim());
        }

        CommandResult exec = executeCommand(cmd, config.backendDir(), DEFAULT_TIMEOUT_SECONDS);
        Map<String, Object> reports = parseSurefireReports();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("suite", "backend-maven-junit5");
        out.put("filter", testFilter == null ? "" : testFilter.trim());
        out.put("exitCode", exec.exitCode());
        out.put("passed", exec.exitCode() == 0);
        out.put("durationMs", exec.durationMs());
        out.put("surefireSummary", reports);
        if (exec.exitCode() != 0) {
            out.put("tailOutput", tailLines(exec.output(), 60));
        }
        return out;
    }

    public Map<String, Object> parseSurefireReports() throws Exception {
        Path reportsDir = config.backendDir().resolve("target/surefire-reports");
        Map<String, Object> summary = new LinkedHashMap<>();
        if (!Files.isDirectory(reportsDir)) {
            summary.put("found", false);
            summary.put("message", "No surefire-reports directory found at " + reportsDir);
            return summary;
        }

        int totalTests = 0;
        int totalFailures = 0;
        int totalErrors = 0;
        int totalSkipped = 0;
        double totalTimeSeconds = 0.0;
        List<Map<String, Object>> suites = new ArrayList<>();
        List<Map<String, String>> failureDetails = new ArrayList<>();

        List<Path> xmlFiles;
        try (Stream<Path> stream = Files.list(reportsDir)) {
            xmlFiles = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().startsWith("TEST-") && p.getFileName().toString().endsWith(".xml"))
                    .sorted()
                    .toList();
        }

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);

        for (Path xml : xmlFiles) {
            Document doc = factory.newDocumentBuilder().parse(xml.toFile());
            Element root = doc.getDocumentElement();
            String name = root.getAttribute("name");
            int tests = parseInt(root.getAttribute("tests"));
            int failures = parseInt(root.getAttribute("failures"));
            int errors = parseInt(root.getAttribute("errors"));
            int skipped = parseInt(root.getAttribute("skipped"));
            double time = parseDouble(root.getAttribute("time"));

            totalTests += tests;
            totalFailures += failures;
            totalErrors += errors;
            totalSkipped += skipped;
            totalTimeSeconds += time;

            Map<String, Object> suiteMap = new LinkedHashMap<>();
            suiteMap.put("name", name);
            suiteMap.put("tests", tests);
            suiteMap.put("failures", failures);
            suiteMap.put("errors", errors);
            suiteMap.put("skipped", skipped);
            suiteMap.put("timeSeconds", time);
            suites.add(suiteMap);

            NodeList testcases = root.getElementsByTagName("testcase");
            for (int i = 0; i < testcases.getLength(); i++) {
                Element tc = (Element) testcases.item(i);
                collectIssue(tc, "failure", name, failureDetails);
                collectIssue(tc, "error", name, failureDetails);
            }
        }

        summary.put("found", true);
        summary.put("suiteCount", suites.size());
        summary.put("totalTests", totalTests);
        summary.put("passed", totalTests - totalFailures - totalErrors - totalSkipped);
        summary.put("failures", totalFailures);
        summary.put("errors", totalErrors);
        summary.put("skipped", totalSkipped);
        summary.put("totalTimeSeconds", Math.round(totalTimeSeconds * 1000.0) / 1000.0);
        summary.put("suites", suites);
        if (!failureDetails.isEmpty()) {
            summary.put("failureDetails", failureDetails);
        }
        return summary;
    }

    public Map<String, Object> runFrontendTests(String testFilter) throws Exception {
        List<String> cmd = new ArrayList<>();
        cmd.add(config.npmCommand());
        cmd.add("test");
        if (testFilter != null && !testFilter.isBlank()) {
            cmd.add("--");
            cmd.add(testFilter.trim());
        }

        CommandResult exec = executeCommand(cmd, config.frontendDir(), DEFAULT_TIMEOUT_SECONDS);
        String cleanOutput = stripAnsi(exec.output());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("suite", "frontend-vitest");
        out.put("filter", testFilter == null ? "" : testFilter.trim());
        out.put("exitCode", exec.exitCode());
        out.put("passed", exec.exitCode() == 0);
        out.put("durationMs", exec.durationMs());

        Matcher filesMatcher = VITEST_FILES.matcher(cleanOutput);
        if (filesMatcher.find()) {
            out.put("testFilesSummary", filesMatcher.group(1).trim());
        }
        Matcher testsMatcher = VITEST_TESTS.matcher(cleanOutput);
        if (testsMatcher.find()) {
            out.put("testsSummary", testsMatcher.group(1).trim());
        }
        out.put("output", tailLines(cleanOutput, 50));
        return out;
    }

    private void collectIssue(Element tc, String tag, String suiteName, List<Map<String, String>> out) {
        NodeList nodes = tc.getElementsByTagName(tag);
        for (int j = 0; j < nodes.getLength(); j++) {
            Element issue = (Element) nodes.item(j);
            out.add(Map.of(
                    "suite", suiteName,
                    "testCase", tc.getAttribute("name"),
                    "kind", tag,
                    "message", issue.getAttribute("message"),
                    "detail", tailLines(issue.getTextContent(), 15)
            ));
        }
    }

    private CommandResult executeCommand(List<String> command, Path workingDir, int timeoutSeconds)
            throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.directory(workingDir.toFile());
        pb.redirectErrorStream(true);
        if (config.javaHome() != null && !config.javaHome().isBlank()) {
            pb.environment().put("JAVA_HOME", config.javaHome());
        }

        long start = System.currentTimeMillis();
        Process process = pb.start();
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();

        Thread readerThread = new Thread(() -> {
            try (InputStream is = process.getInputStream()) {
                is.transferTo(buffer);
            } catch (IOException ignored) {
                // Stream closed on process termination
            }
        });
        readerThread.setDaemon(true);
        readerThread.start();

        boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            readerThread.join(2000);
            throw new IllegalStateException("Command timed out after " + timeoutSeconds + "s: " + String.join(" ", command));
        }
        readerThread.join(2000);
        long duration = System.currentTimeMillis() - start;
        return new CommandResult(process.exitValue(), duration, buffer.toString(StandardCharsets.UTF_8));
    }

    private static int parseInt(String val) {
        if (val == null || val.isBlank()) {
            return 0;
        }
        return Integer.parseInt(val.trim());
    }

    private static double parseDouble(String val) {
        if (val == null || val.isBlank()) {
            return 0.0;
        }
        return Double.parseDouble(val.trim());
    }

    private static String stripAnsi(String text) {
        return text.replaceAll("\\u001B\\[[;\\d]*m", "");
    }

    private static String tailLines(String text, int maxLines) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String[] lines = text.split("\\R");
        int start = Math.max(0, lines.length - maxLines);
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < lines.length; i++) {
            sb.append(lines[i]).append('\n');
        }
        return sb.toString().trim();
    }

    private record CommandResult(int exitCode, long durationMs, String output) {}
}
