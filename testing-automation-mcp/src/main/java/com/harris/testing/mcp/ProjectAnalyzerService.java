package com.harris.testing.mcp;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Scans the LeitnerCards project workspace (backend + frontend + migrations) and
 * reports architecture inventory, REST endpoints, and test coverage gaps.
 */
public final class ProjectAnalyzerService {

    private static final Pattern CLASS_REQUEST_MAPPING = Pattern.compile("@RequestMapping\\(\"([^\"]+)\"\\)");
    private static final Pattern METHOD_MAPPING = Pattern.compile(
            "@(Get|Post|Put|Delete|Patch)Mapping(?:\\((?:value\\s*=\\s*)?\"([^\"]*)\"[^)]*\\))?"
    );

    private final McpConfig config;

    public ProjectAnalyzerService(McpConfig config) {
        this.config = config;
    }

    public Map<String, Object> analyze() throws IOException {
        Map<String, Object> analysis = new LinkedHashMap<>();
        analysis.put("projectRoot", config.projectRoot().toString());
        analysis.put("projectName", "LeitnerCards (Flashcards with Spaced Repetition)");

        Path backendMain = config.backendDir().resolve("src/main/java/com/harris/flashcards");
        Path backendTest = config.backendDir().resolve("src/test/java/com/harris/flashcards");
        Path migrationsDir = config.backendDir().resolve("src/main/resources/db/migration");
        Path frontendSrc = config.frontendDir().resolve("src");

        List<String> controllers = listJavaNames(backendMain.resolve("controller"));
        List<String> services = listJavaNames(backendMain.resolve("service"));
        List<String> repositories = listJavaNames(backendMain.resolve("repository"));
        List<String> models = listJavaNames(backendMain.resolve("model"));
        List<String> dtos = listJavaNames(backendMain.resolve("dto"));
        List<String> backendTests = listJavaNamesRecursive(backendTest);
        List<String> migrations = listFileNames(migrationsDir);

        List<String> frontendPages = listJsNames(frontendSrc.resolve("pages"), ".jsx", ".test.jsx");
        List<String> frontendComponents = listJsNames(frontendSrc.resolve("components"), ".jsx", ".test.jsx");
        List<String> frontendTests = listMatchingFiles(frontendSrc, ".test.");

        List<Map<String, String>> endpoints = extractEndpoints(backendMain.resolve("controller"));

        Map<String, Object> backendInfo = new LinkedHashMap<>();
        backendInfo.put("stack", "Spring Boot 3.4.3 / Java 17+ / Spring Security JWT / JPA / Flyway / MySQL 8.4 + H2");
        backendInfo.put("controllers", controllers);
        backendInfo.put("services", services);
        backendInfo.put("repositories", repositories);
        backendInfo.put("models", models);
        backendInfo.put("dtos", dtos);
        backendInfo.put("migrations", migrations);
        backendInfo.put("testFiles", backendTests);
        backendInfo.put("endpoints", endpoints);

        Map<String, Object> frontendInfo = new LinkedHashMap<>();
        frontendInfo.put("stack", "React 18.3.1 / Vite 6 / React Router 6 / Vitest + Testing Library");
        frontendInfo.put("pages", frontendPages);
        frontendInfo.put("components", frontendComponents);
        frontendInfo.put("testFiles", frontendTests);

        List<String> coverageGaps = computeCoverageGaps(controllers, services, backendTests, frontendPages, frontendComponents, frontendTests);

        analysis.put("backend", backendInfo);
        analysis.put("frontend", frontendInfo);
        analysis.put("seededAccounts", List.of(
                Map.of("role", "USER", "email", "learner@flashcards.dev", "password", "Password123!"),
                Map.of("role", "ADMIN", "email", "admin@flashcards.dev", "password", "Admin123!")
        ));
        analysis.put("coverageGaps", coverageGaps);
        return analysis;
    }

    public String analyzeAsMarkdown() throws IOException {
        Map<String, Object> data = analyze();
        @SuppressWarnings("unchecked")
        Map<String, Object> backend = (Map<String, Object>) data.get("backend");
        @SuppressWarnings("unchecked")
        Map<String, Object> frontend = (Map<String, Object>) data.get("frontend");
        @SuppressWarnings("unchecked")
        List<Map<String, String>> endpoints = (List<Map<String, String>>) backend.get("endpoints");
        @SuppressWarnings("unchecked")
        List<String> gaps = (List<String>) data.get("coverageGaps");

        StringBuilder sb = new StringBuilder();
        sb.append("# Project Analysis: ").append(data.get("projectName")).append("\n\n");
        sb.append("- **Project Root:** `").append(data.get("projectRoot")).append("`\n");
        sb.append("- **Backend Stack:** ").append(backend.get("stack")).append("\n");
        sb.append("- **Frontend Stack:** ").append(frontend.get("stack")).append("\n\n");

        sb.append("## REST API Endpoints (").append(endpoints.size()).append(")\n");
        for (Map<String, String> ep : endpoints) {
            sb.append("- `").append(ep.get("method")).append(" ").append(ep.get("path"))
                    .append("` (").append(ep.get("controller")).append(")\n");
        }

        sb.append("\n## Existing Tests\n");
        sb.append("- **Backend Tests:** ").append(backend.get("testFiles")).append("\n");
        sb.append("- **Frontend Tests:** ").append(frontend.get("testFiles")).append("\n\n");

        sb.append("## Identified Test Coverage Gaps\n");
        for (String gap : gaps) {
            sb.append("- ").append(gap).append("\n");
        }
        return sb.toString();
    }

    private List<Map<String, String>> extractEndpoints(Path controllerDir) throws IOException {
        List<Map<String, String>> endpoints = new ArrayList<>();
        if (!Files.isDirectory(controllerDir)) {
            return endpoints;
        }
        try (Stream<Path> files = Files.list(controllerDir)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).sorted().toList()) {
                String content = Files.readString(file, StandardCharsets.UTF_8);
                String classPrefix = "";
                Matcher classMatcher = CLASS_REQUEST_MAPPING.matcher(content);
                if (classMatcher.find()) {
                    classPrefix = classMatcher.group(1);
                }

                String[] lines = content.split("\\R");
                for (String line : lines) {
                    String trimmed = line.trim();
                    if (trimmed.startsWith("@RequestMapping")) {
                        continue;
                    }
                    Matcher m = METHOD_MAPPING.matcher(trimmed);
                    if (m.find()) {
                        String verb = m.group(1).toUpperCase();
                        String subPath = m.group(2) == null ? "" : m.group(2);
                        String fullPath = normalizePath(classPrefix, subPath);
                        endpoints.add(Map.of(
                                "controller", file.getFileName().toString().replace(".java", ""),
                                "method", verb,
                                "path", fullPath
                        ));
                    }
                }
            }
        }
        return endpoints;
    }

    private String normalizePath(String prefix, String sub) {
        String p = prefix == null ? "" : prefix.trim();
        String s = sub == null ? "" : sub.trim();
        if (s.isEmpty()) {
            return p;
        }
        if (p.endsWith("/") && s.startsWith("/")) {
            return p + s.substring(1);
        }
        if (!p.isEmpty() && !p.endsWith("/") && !s.startsWith("/")) {
            return p + "/" + s;
        }
        return p + s;
    }

    private List<String> computeCoverageGaps(List<String> controllers,
                                             List<String> services,
                                             List<String> backendTests,
                                             List<String> pages,
                                             List<String> components,
                                             List<String> frontendTests) {
        List<String> gaps = new ArrayList<>();
        Set<String> testSet = new TreeSet<>(backendTests);

        for (String service : services) {
            if (!testSet.contains(service + "Test")) {
                gaps.add("Backend service without dedicated unit test: " + service);
            }
        }
        for (String controller : controllers) {
            if (!testSet.contains(controller + "Test")) {
                gaps.add("Backend controller without dedicated slice/unit test (covered only partially via integration test): " + controller);
            }
        }
        Set<String> feTestSet = frontendTests.stream()
                .map(name -> name.replace(".test.jsx", "").replace(".test.js", ""))
                .collect(Collectors.toSet());

        for (String page : pages) {
            if (!feTestSet.contains(page)) {
                gaps.add("Frontend page without Vitest component test: " + page);
            }
        }
        for (String comp : components) {
            if (!feTestSet.contains(comp)) {
                gaps.add("Frontend component without Vitest component test: " + comp);
            }
        }
        gaps.add("No automated browser E2E suite verifying full UI + backend integration (login -> create deck -> study -> stats).");
        return gaps;
    }

    private List<String> listJavaNames(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.list(dir)) {
            return stream.filter(p -> p.toString().endsWith(".java"))
                    .map(p -> p.getFileName().toString().replace(".java", ""))
                    .sorted()
                    .toList();
        }
    }

    private List<String> listJavaNamesRecursive(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.walk(dir)) {
            return stream.filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java"))
                    .map(p -> p.getFileName().toString().replace(".java", ""))
                    .sorted()
                    .toList();
        }
    }

    private List<String> listFileNames(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.list(dir)) {
            return stream.filter(Files::isRegularFile)
                    .map(p -> p.getFileName().toString())
                    .sorted()
                    .toList();
        }
    }

    private List<String> listJsNames(Path dir, String includeSuffix, String excludeContains) throws IOException {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.list(dir)) {
            return stream.filter(Files::isRegularFile)
                    .map(p -> p.getFileName().toString())
                    .filter(name -> name.endsWith(includeSuffix) && !name.contains(excludeContains))
                    .map(name -> name.substring(0, name.length() - includeSuffix.length()))
                    .sorted()
                    .toList();
        }
    }

    private List<String> listMatchingFiles(Path dir, String substring) throws IOException {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.walk(dir)) {
            return stream.filter(Files::isRegularFile)
                    .map(p -> p.getFileName().toString())
                    .filter(name -> name.contains(substring))
                    .sorted()
                    .toList();
        }
    }
}
