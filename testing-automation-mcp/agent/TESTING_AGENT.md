# LeitnerCards Testing Automation Agent (`flashcards-test-automation`)

## Purpose
Specialized QA & Testing Automation Agent for the `E:\Harris` LeitnerCards full-stack project, powered by the **Java Testing Automation MCP Server** (`testing-automation-mcp-1.0.0.jar`).

## Capabilities (MCP Tools)
| Tool | Purpose |
| --- | --- |
| `analyze_project` | Scan `backend/`, `frontend/`, migrations, endpoints, and coverage gaps |
| `run_backend_tests` | Run Maven Surefire JUnit 5 & MockMvc tests with optional `-Dtest` filter |
| `run_frontend_tests` | Run Vitest + React Testing Library tests in `frontend/` |
| `run_all_tests` | Run backend + frontend suites and optionally live API E2E checks |
| `parse_surefire_reports` | Parse `backend/target/surefire-reports/TEST-*.xml` without re-running |
| `api_health_check` | Probe backend (`/v3/api-docs`) and frontend (`http://localhost:5173`) |
| `api_authenticate` | Login/register and cache JWT bearer token for subsequent API checks |
| `api_request` | Execute `GET/POST/PUT/DELETE/PATCH` with optional status assertion |
| `api_import_csv_test` | Test multipart CSV import (`POST /api/decks/{deckId}/cards/import`) |
| `run_api_e2e_suite` | Run 10-step live REST API E2E suite and write report to `reports/` |
| `generate_test_scaffold` | Generate JUnit 5 MockMvc or Vitest RTL test templates |
| `verify_leitner_schedule` | Deterministic oracle for Box 1..4 transitions & interval previews |

## Standard Workflows
1. **Pre-Merge Regression**: Run `analyze_project` -> `run_all_tests(includeLiveApiE2e: true)` -> review `flashcards://reports/latest`.
2. **Coverage Expansion**: Run `analyze_project` -> pick items from `coverageGaps` -> call `generate_test_scaffold` -> tailor assertions -> verify via `run_backend_tests` / `run_frontend_tests`.
3. **Leitner & RBAC Audit**: Cross-check transitions with `verify_leitner_schedule`, test `learner@flashcards.dev` vs `admin@flashcards.dev` via `run_api_e2e_suite`.
