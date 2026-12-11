# Testing Automation MCP Server (`testing-automation-mcp`)

Java Model Context Protocol (MCP) server and Testing Automation Agent for the **LeitnerCards** project (`E:\Harris`).

> See **[USER_GUIDE.md](./USER_GUIDE.md)** for complete setup, Antigravity/MCP client configuration, example prompts, tool reference, and troubleshooting.

## Structure
```text
testing-automation-mcp/
├── pom.xml                           # Maven project (Java 17+, MCP SDK 0.10.0, Jackson, JUnit 5)
├── run-mcp.cmd                       # Windows stdio launcher
├── src/
│   ├── main/java/com/harris/testing/mcp/
│   │   ├── TestingAutomationMcpApplication.java  # MCP Server entrypoint (12 tools, 3 resources, 3 prompts)
│   │   ├── McpConfig.java                        # Workspace, JDK, Maven, npm, URL resolution
│   │   ├── ProjectAnalyzerService.java           # Codebase, endpoint, and gap scanner
│   │   ├── ProcessTestRunnerService.java         # Maven Surefire & Vitest runner + XML parser
│   │   ├── ApiAutomationClient.java              # Stateful JWT HttpClient & multipart CSV tester
│   │   ├── FlashcardsApiE2eRunner.java           # 10-step automated Java REST API E2E suite
│   │   ├── TestScaffoldGeneratorService.java     # JUnit 5 & Vitest test generator
│   │   ├── LeitnerOracleService.java             # Leitner 4-box schedule oracle
│   │   └── ToolSupport.java                      # JSON & CallToolResult utilities
│   ├── main/resources/logback.xml                # Routes all logs strictly to stderr
│   └── test/java/com/harris/testing/mcp/
│       └── TestingAutomationMcpTests.java        # Unit & stdio JSON-RPC handshake tests
├── agent/
│   ├── PROJECT_ANALYSIS.md           # Full codebase & coverage analysis
│   └── TESTING_AGENT.md              # Agent specification & runbook
└── reports/                          # Generated E2E Markdown & JSON reports
```

## Build & Verify
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-26.0.2"
cd E:\Harris\testing-automation-mcp
mvn -o package
```

## Antigravity Registration
Registered automatically as a workspace plugin at `.agents/plugins/flashcards-test-automation/`:
- `plugin.json`
- `mcp_config.json`
- `rules/AGENTS.md`
- `skills/test-automation-agent/SKILL.md`
