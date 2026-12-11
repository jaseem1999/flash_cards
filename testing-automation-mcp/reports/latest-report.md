# LeitnerCards Automated API E2E Report

- **Timestamp:** 2026-12-11T08:58:01.507084300Z
- **Target Base URL:** `http://localhost:8080`
- **Result:** PASSED (11/11)

| Check | Status | Details |
| --- | --- | --- |
| 1. Unauthenticated access returns 401 ApiErrorResponse | PASS | `status=401` |
| 2. Seeded USER login (learner@flashcards.dev) | PASS | `status=200` |
| 3. RBAC enforcement (USER=403, ADMIN=200 on /api/admin/overview) | PASS | `userStatus=403, adminStatus=200` |
| 4. Register new user without leaking passwordHash | PASS | `status=201, email=qa_5a20088a@example.com` |
| 5. Create deck (201) & duplicate name conflict (409) | PASS | `deckId=4, dupStatus=409` |
| 6. Invalid card returns 400 with fieldErrors.frontText | PASS | `status=400` |
| 7. Multipart CSV import reports 2 imported, 1 skipped | PASS | `body={"deckId":4,"importedCount":2,"skippedCount":1,"errors":[{"lineNumber":4,"message":"Expected at least 2 columns (front, back)"}]}` |
| 8. Study queue + EASY review advances Box 1 -> Box 3 (7d) | PASS | `cardId=10, review={"cardId":10,"deckId":4,"rating":"EASY","previousBox":1,"newBox":3,"intervalDays":7,"nextReviewDate":"2026-12-18","remainingDueToday":1}` |
| 9. Stats aggregation reflects review, accuracy=100%, streak>=1 | PASS | `status=200` |
| 10. Cross-user deck access rejected with 403 Forbidden | PASS | `status=403` |
| 11. Cleanup E2E test deck (204 No Content) | PASS | `status=204` |
