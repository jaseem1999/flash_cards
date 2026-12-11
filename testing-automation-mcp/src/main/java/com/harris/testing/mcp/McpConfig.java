package com.harris.testing.mcp;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Resolves workspace paths, Java/Maven/npm executables, and target service URLs.
 */
public final class McpConfig {

    private final Path projectRoot;
    private final Path backendDir;
    private final Path frontendDir;
    private final Path mcpRootDir;
    private final Path reportsDir;
    private final String defaultBackendUrl;
    private final String defaultFrontendUrl;
    private final String javaHome;
    private final String mavenCommand;
    private final String npmCommand;

    private McpConfig(Path projectRoot,
                      Path mcpRootDir,
                      String defaultBackendUrl,
                      String defaultFrontendUrl,
                      String javaHome,
                      String mavenCommand,
                      String npmCommand) {
        this.projectRoot = projectRoot.toAbsolutePath().normalize();
        this.backendDir = this.projectRoot.resolve("backend");
        this.frontendDir = this.projectRoot.resolve("frontend");
        this.mcpRootDir = mcpRootDir.toAbsolutePath().normalize();
        this.reportsDir = this.mcpRootDir.resolve("reports");
        this.defaultBackendUrl = stripTrailingSlash(defaultBackendUrl);
        this.defaultFrontendUrl = stripTrailingSlash(defaultFrontendUrl);
        this.javaHome = javaHome;
        this.mavenCommand = mavenCommand;
        this.npmCommand = npmCommand;
    }

    public static McpConfig detect() {
        Path root = resolveProjectRoot();
        Path mcpRoot = root.resolve("testing-automation-mcp");
        String backendUrl = envOrDefault("BACKEND_BASE_URL", "http://localhost:8080");
        String frontendUrl = envOrDefault("FRONTEND_BASE_URL", "http://localhost:5173");
        String javaHome = resolveJavaHome();
        String mvnCmd = resolveExecutable("MVN_CMD", isWindows() ? "mvn.cmd" : "mvn",
                "C:\\Program Files\\apache-maven-3.9.16\\bin\\mvn.cmd");
        String npmCmd = resolveExecutable("NPM_CMD", isWindows() ? "npm.cmd" : "npm",
                "C:\\Program Files\\nodejs\\npm.cmd");
        return new McpConfig(root, mcpRoot, backendUrl, frontendUrl, javaHome, mvnCmd, npmCmd);
    }

    private static Path resolveProjectRoot() {
        String envRoot = System.getenv("FLASHCARDS_PROJECT_ROOT");
        if (envRoot != null && !envRoot.isBlank()) {
            Path candidate = Paths.get(envRoot);
            if (isProjectRoot(candidate)) {
                return candidate;
            }
        }
        Path current = Paths.get("").toAbsolutePath().normalize();
        for (Path p = current; p != null; p = p.getParent()) {
            if (isProjectRoot(p)) {
                return p;
            }
        }
        Path fallback = Paths.get("E:\\Harris");
        if (isProjectRoot(fallback)) {
            return fallback;
        }
        return current;
    }

    private static boolean isProjectRoot(Path dir) {
        return Files.exists(dir.resolve("backend").resolve("pom.xml"))
                && Files.exists(dir.resolve("frontend").resolve("package.json"));
    }

    private static String resolveJavaHome() {
        String envJavaHome = System.getenv("JAVA_HOME");
        if (envJavaHome != null && !envJavaHome.isBlank() && Files.isDirectory(Paths.get(envJavaHome))) {
            return envJavaHome;
        }
        Path javaDir = Paths.get("C:\\Program Files\\Java");
        if (Files.isDirectory(javaDir)) {
            try (Stream<Path> dirs = Files.list(javaDir)) {
                Optional<Path> jdk = dirs
                        .filter(Files::isDirectory)
                        .filter(p -> p.getFileName().toString().toLowerCase().startsWith("jdk"))
                        .max(Comparator.comparing(p -> p.getFileName().toString()));
                if (jdk.isPresent()) {
                    return jdk.get().toAbsolutePath().toString();
                }
            } catch (Exception ignored) {
                // Fall through to java.home property
            }
        }
        return System.getProperty("java.home");
    }

    private static String resolveExecutable(String envKey, String defaultCmd, String windowsFallback) {
        String fromEnv = System.getenv(envKey);
        if (fromEnv != null && !fromEnv.isBlank()) {
            return fromEnv;
        }
        if (isWindows() && Files.exists(Paths.get(windowsFallback))) {
            return windowsFallback;
        }
        return defaultCmd;
    }

    private static String envOrDefault(String key, String fallback) {
        String val = System.getenv(key);
        return (val == null || val.isBlank()) ? fallback : val.trim();
    }

    private static String stripTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    public static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase().contains("win");
    }

    public Path projectRoot() {
        return projectRoot;
    }

    public Path backendDir() {
        return backendDir;
    }

    public Path frontendDir() {
        return frontendDir;
    }

    public Path mcpRootDir() {
        return mcpRootDir;
    }

    public Path reportsDir() {
        return reportsDir;
    }

    public String defaultBackendUrl() {
        return defaultBackendUrl;
    }

    public String defaultFrontendUrl() {
        return defaultFrontendUrl;
    }

    public String javaHome() {
        return javaHome;
    }

    public String mavenCommand() {
        return mavenCommand;
    }

    public String npmCommand() {
        return npmCommand;
    }
}
