# LeitnerCards Testing Automation MCP & Agent — User Guide

This guide explains how to set up, connect, and use the **Java Testing Automation MCP Server** (`harris-flashcards-test-mcp`) and **Testing Automation Agent** (`flashcards-test-automation`) created for `E:\Harris`.

---

## 1. Prerequisites

- **Java JDK 17+** (verified on JDK 26 at `C:\Program Files\Java\jdk-26.0.2`)
- **Apache Maven 3.9+** (for building the MCP JAR or running backend tests)
- **Node.js 18+ & npm** (for running frontend Vitest tests; note `npm.cmd` is used automatically on Windows to avoid PowerShell script execution policy blocks)
- **Optional (only for live API E2E testing):** Running LeitnerCards backend at `http://localhost:8080` (via `docker compose up --build` or `mvn spring-boot:run`) and frontend at `http://localhost:5173`.

---

## 2. Folder & File Overview

- **Main Java MCP & Agent Folder:** `E:\Harris\testing-automation-mcp\`
  - `target\testing-automation-mcp-1.0.0.jar` — Self-contained executable MCP server JAR
  - `run-mcp.cmd` — Windows stdio launcher script
  - `agent\PROJECT_ANALYSIS.md` — Detailed architecture, endpoints, and test coverage gap analysis
  - `agent\TESTING_AGENT.md` — Agent capabilities and workflows
  - `reports\` — Generated E2E Markdown (`latest-report.md`) and timestamped JSON reports
- **Antigravity Workspace Plugin:** `E:\Harris\.agents\plugins\flashcards-test-automation\`
  - `plugin.json` — Plugin manifest
  - `mcp_config.json` — Registers `flashcards-test-automation` MCP server over stdio
  - `rules\AGENTS.md` — Always-active QA rules and Leitner/security invariants
  - `skills\test-automation-agent\SKILL.md` — Step-by-step testing automation skill workflow

---

## 3. How to Connect & Activate

### Option A: Using Antigravity (Automatic)
Because `.agents\plugins\flashcards-test-automation\` lives inside `E:\Harris`, Antigravity discovers the plugin automatically when you open or start a new conversation in `E:\Harris`.

> **Important:** If you had an Antigravity session open *before* the plugin was created, start a **new session** (or reload) so Antigravity connects to the `flashcards-test-automation` MCP server and loads its 12 tools.

### Option B: Connecting Another MCP Client (VS Code, Cursor, Claude Desktop, etc.)
Add this entry to your MCP client's `mcp_config.json` (matching `E:\Harris\.agents\plugins\flashcards-test-automation\mcp_config.json`):

```json
{
  "mcpServers": {
    "flashcards-test-automation": {
      "command": "C:\\Program Files\\Java\\jdk-26.0.2\\bin\\java.exe",
      "args": [
        "-jar",
        "E:\\Harris\\testing-automation-mcp\\target\\testing-automation-mcp-1.0.0.jar"
      ],
      "env": {
        "FLASHCARDS_PROJECT_ROOT": "E:\\Harris",
        "BACKEND_BASE_URL": "http://localhost:8080",
        "FRONTEND_BASE_URL": "http://localhost:5173"
      }
    }
  }
}
```

Or point `"command"` to `E:\Harris\testing-automation-mcp\run-mcp.cmd` with `"args": []`.

### Environment Variables (Optional Overrides)
| Variable | Default | Purpose |
| --- | --- | --- |
| `FLASHCARDS_PROJECT_ROOT` | Auto-detected (`E:\Harris`) | Root directory containing `backend/` and `frontend/` |
| `BACKEND_BASE_URL` | `http://localhost:8080` | Base URL for live API health, auth, and E2E checks |
| `FRONTEND_BASE_URL` | `http://localhost:5173` | Base URL for frontend health probe |
| `MVN_CMD` | `mvn.cmd` / `C:\Program Files\apache-maven-3.9.16\bin\mvn.cmd` | Maven executable |
| `NPM_CMD` | `npm.cmd` / `C:\Program Files\nodejs\npm.cmd` | npm executable |

---

## 4. What You Can Ask the Testing Agent (Example Prompts)

Once connected, just ask in natural language:

1. **Run all existing tests:**
   > *"Run all backend and frontend tests and summarize the results."*
   *(Calls `run_all_tests` or `run_backend_tests` + `run_frontend_tests`.)*

2. **Analyze coverage & find gaps:**
   > *"Analyze the project and show which controllers, services, and React pages lack tests."*
   *(Calls `analyze_project`.)*

3. **Run live end-to-end API regression:**
   > *"Check if the backend is running and execute the full API E2E suite."*
   *(Calls `api_health_check`, then `run_api_e2e_suite`, and saves `reports/latest-report.md`.)*

4. **Test a specific endpoint or CSV import:**
   > *"Authenticate as `learner@flashcards.dev`, import a sample CSV into deck 1, and verify `importedCount`."*
   *(Calls `api_authenticate` -> `api_import_csv_test`.)*

5. **Verify Leitner scheduling math:**
   > *"Verify what box and next review date a card in Box 2 gets when rated EASY today."*
   *(Calls `verify_leitner_schedule`.)*

6. **Generate new automated tests:**
   > *"Generate a JUnit 5 MockMvc test for `AdminController` and a Vitest test for `StudyPage`."*
   *(Calls `generate_test_scaffold`.)*

---

## 5. Complete MCP Reference

### Tools (12)

| Tool | Required Args | Optional Args | What It Does |
| --- | --- | --- | --- |
| `analyze_project` | — | `format` (`"json"` \| `"markdown"`) | Scans `backend/`, `frontend/`, Flyway SQL, endpoints, and test coverage gaps |
| `run_backend_tests` | — | `testFilter` (e.g. `StudyServiceTest`) | Runs `mvn test` in `backend/` and parses `TEST-*.xml` Surefire reports |
| `run_frontend_tests` | — | `testFilter` | Runs `npm.cmd test` (Vitest) in `frontend/` |
| `run_all_tests` | — | `includeLiveApiE2e` (`false`), `backendUrl` | Runs backend + frontend tests, plus live API E2E if `includeLiveApiE2e: true` and backend is reachable |
| `parse_surefire_reports` | — | — | Reads existing `backend/target/surefire-reports/TEST-*.xml` without re-running Maven |
| `api_health_check` | — | `backendUrl`, `frontendUrl` | Probes backend `/v3/api-docs` and frontend URL |
| `api_authenticate` | `email`, `password` | `baseUrl`, `username`, `registerIfMissing` | Calls `/api/auth/login` (or `/api/auth/register` if `registerIfMissing: true`) and caches JWT by email |
| `api_request` | `method`, `path` | `baseUrl`, `jsonBody`, `authEmail`, `bearerToken`, `expectedStatus` | Sends HTTP request (`GET`, `POST`, `PUT`, `DELETE`, `PATCH`) with optional status assertion |
| `api_import_csv_test` | `deckId`, `csvContent` | `baseUrl`, `fileName`, `authEmail`, `bearerToken` | Sends `multipart/form-data` CSV upload to `/api/decks/{deckId}/cards/import` |
| `run_api_e2e_suite` | — | `baseUrl`, `cleanup` (`true`) | Runs 10-step E2E checks (401, RBAC, registration, Deck CRUD/409, 400 `fieldErrors`, CSV import, Leitner `EASY` review, stats, 403 isolation) and writes `reports/latest-report.md` |
| `generate_test_scaffold` | `layer`, `targetName` | — | Generates JUnit 5 + MockMvc (`"backend"`) or Vitest + RTL (`"frontend"`) test template |
| `verify_leitner_schedule` | `currentBox` (`1..4`), `rating` (`AGAIN`\|`GOOD`\|`EASY`) | `reviewDate` (`YYYY-MM-DD`) | Computes exact expected `newBox`, `intervalDays`, `nextReviewDate`, and rating previews |

### Seeded Test Accounts (from `V2__seed_data.sql`)
- **USER:** `learner@flashcards.dev` / `Password123!`
- **ADMIN:** `admin@flashcards.dev` / `Admin123!`

### Resources (3)
- `flashcards://project/analysis` — Markdown project & gap analysis
- `flashcards://api/endpoints` — JSON endpoint inventory & seeded credentials
- `flashcards://reports/latest` — Latest report from `testing-automation-mcp/reports/latest-report.md`

### Prompts (3)
- `qa-full-regression` — End-to-end regression workflow (optional `backendUrl`)
- `generate-missing-tests` — Coverage gap discovery and test scaffold generation
- `verify-leitner-and-security` — Leitner scheduling & JWT/RBAC verification

---

## 6. Running & Rebuilding Manually (CLI)

### Rebuild the Java MCP Server
If you edit any Java source file in `testing-automation-mcp/src/`:

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-26.0.2"
cd E:\Harris\testing-automation-mcp
mvn -o clean package
```

This runs the 5 MCP unit/handshake tests and rebuilds `target\testing-automation-mcp-1.0.0.jar`.

### Start the App Stack for Live E2E Testing
```powershell
cd E:\Harris
docker compose up --build
```
Once `http://localhost:8080/v3/api-docs` is up, ask the agent to run `run_api_e2e_suite` and inspect `testing-automation-mcp\reports\latest-report.md`.

---

## 7. Troubleshooting

- **MCP tools not visible yet:** Start a new conversation in `E:\Harris` so Antigravity loads `.agents\plugins\flashcards-test-automation\mcp_config.json`.
- **`api_health_check` shows `reachable: false`:** Start the backend (`docker compose up` or `mvn spring-boot:run` in `E:\Harris\backend`) before running `run_api_e2e_suite` or `api_request`. Unit/MockMvc tests (`run_backend_tests`) and Vitest (`run_frontend_tests`) work offline without starting any server.
- **`JAVA_HOME` error in PowerShell:** Set `$env:JAVA_HOME = "C:\Program Files\Java\jdk-26.0.2"` before running `mvn`. The MCP server JAR and `run-mcp.cmd` resolve JDK 26 automatically.
- **PowerShell `npm.ps1` ExecutionPolicy error:** Use `npm.cmd test` instead of `npm test` in PowerShell. The MCP server's `run_frontend_tests` tool already invokes `npm.cmd`.
