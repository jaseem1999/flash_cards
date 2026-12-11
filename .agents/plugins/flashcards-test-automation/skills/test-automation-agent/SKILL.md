---
name: test-automation-agent
description: >-
  Testing automation agent for the LeitnerCards project (E:\Harris). Use this skill
  when asked to analyze test coverage, run backend/frontend/API E2E test suites,
  verify Leitner box scheduling rules, or generate new automated JUnit 5 / Vitest tests.
---

# LeitnerCards Testing Automation Agent

Follow this workflow when automating or executing tests in `E:\Harris`:

## 1. Project & Coverage Discovery
1. Call `analyze_project` (or read `flashcards://project/analysis`) to inspect endpoints, existing tests, and `coverageGaps`.
2. Read `E:\Harris\testing-automation-mcp\agent\PROJECT_ANALYSIS.md` if deeper architectural context is needed.

## 2. Automated Test Execution
1. Run `run_backend_tests` (Maven JUnit 5 + Spring Boot MockMvc) and `run_frontend_tests` (Vitest + RTL), or `run_all_tests` to execute both.
2. Check if live services are up with `api_health_check`.
3. If the backend is running, run `run_api_e2e_suite` to verify end-to-end Auth, RBAC, Decks, Card Validation, CSV Import, Leitner Study flow, Stats, and Ownership isolation, and generate `testing-automation-mcp/reports/latest-report.md`.

## 3. Targeted API & Leitner Oracle Checks
- Use `api_authenticate` -> `api_request` / `api_import_csv_test` to probe individual endpoints.
- Use `verify_leitner_schedule` as the source of truth when asserting box transitions (`AGAIN`, `GOOD`, `EASY`).

## 4. Generating Missing Tests
- Pick an uncovered controller, service, or React page/component from `coverageGaps`.
- Call `generate_test_scaffold` (`layer: "backend"` or `"frontend"`) and refine assertions before saving to `backend/src/test/...` or `frontend/src/...`.
- Re-run `run_backend_tests` or `run_frontend_tests` to verify all tests pass.
