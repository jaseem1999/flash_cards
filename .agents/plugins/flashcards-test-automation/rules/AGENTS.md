# LeitnerCards Testing Automation Agent Rules

When performing QA, test generation, or test execution in `E:\Harris`:

1. **Prefer MCP Tools**: Use the `flashcards-test-automation` Java MCP server tools (`analyze_project`, `run_backend_tests`, `run_frontend_tests`, `run_all_tests`, `run_api_e2e_suite`, `verify_leitner_schedule`, `generate_test_scaffold`) for repeatable automated verification.
2. **Leitner Schedule Invariants**:
   - Newly created or CSV-imported cards start in **Box 1** with `nextReviewDate = today`.
   - Intervals: Box 1 = `1d`, Box 2 = `3d`, Box 3 = `7d`, Box 4 = `14d`.
   - Ratings: `AGAIN` -> Box 1 (`+1d`, increments `lapseCount`), `GOOD` -> `min(box + 1, 4)`, `EASY` -> `min(box + 2, 4)`.
3. **Security & Contract Verification**:
   - Never expose `passwordHash` in auth responses.
   - Verify unauthenticated `/api/**` returns `401` `ApiErrorResponse` JSON.
   - Verify cross-user deck/card access returns `403` and missing resources return `404`.
   - Verify `/api/admin/**` rejects `USER` with `403` and allows `ADMIN` (`200`).
4. **Workspace Boundaries**: Save generated E2E reports in `testing-automation-mcp/reports/` and never commit secrets or `.env` files.
