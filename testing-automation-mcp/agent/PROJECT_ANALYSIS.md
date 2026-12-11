# Detailed Project Analysis — LeitnerCards (`E:\Harris`)

## 1. Overview & Architecture
LeitnerCards is a full-stack **Spaced Repetition Flashcards** web application structured as a two-tier monorepo:
- **Backend (`backend/`)**: Java 17+ / Spring Boot 3.4.3 REST API with Spring Security (stateless JWT), Spring Data JPA (Hibernate), Flyway database migrations, MySQL 8.4 (production/Docker) and H2 MySQL-mode (integration tests), Apache Commons CSV, and Springdoc OpenAPI (`/swagger-ui.html`).
- **Frontend (`frontend/`)**: React 18.3.1 + Vite 6 + React Router 6 + `lucide-react`, tested via Vitest + React Testing Library (`jsdom`).
- **Infrastructure**: `docker-compose.yml` orchestrates `mysql:8.4` (`3306`), `backend` (`8080`), and `frontend` (`5173 -> 80` via nginx).

---

## 2. Database Schema & Seed Data
Flyway migrations reside in `backend/src/main/resources/db/migration/`:
1. **`V1__init_schema.sql`**:
   - `users(id, username UK, email UK, password_hash, role CHECK ('USER','ADMIN'), created_at)`
   - `decks(id, user_id FK->users CASCADE, name, description, created_at, updated_at, UNIQUE(user_id, name))`
   - `cards(id, deck_id FK->decks CASCADE, front_text, back_text, tags, box_number CHECK 1..4, next_review_date DATE, last_reviewed_at, review_count, lapse_count, created_at, updated_at)`
   - `review_logs(id, user_id FK, deck_id FK, card_id FK, rating CHECK ('AGAIN','GOOD','EASY'), previous_box 1..4, new_box 1..4, interval_days, reviewed_date DATE, reviewed_at)`
   - Key indexes: `idx_decks_user_id`, `idx_cards_deck_due`, `idx_cards_deck_box`, `idx_review_logs_user_date`, `idx_review_logs_deck_date`, `idx_review_logs_card_id`.
2. **`V2__seed_data.sql`**:
   - **`USER`**: `learner@flashcards.dev` / `Password123!` — 2 decks (*Java & Spring Boot*, *MySQL & Indexing*), 8 cards across Boxes 1–4, 5 historical review logs.
   - **`ADMIN`**: `admin@flashcards.dev` / `Admin123!` — 1 deck (*System Design Basics*), 1 card.

---

## 3. Backend Domain & API Inventory (17 Endpoints)
- **Authentication (`/api/auth`)**
  - `POST /api/auth/register` (public, `201`) — Validates username (3–50), email, password (8–100); checks case-insensitive uniqueness (`409`); returns JWT + `UserSummary` (never exposes `passwordHash`).
  - `POST /api/auth/login` (public, `200`) — Authenticates via `AuthenticationManager` + BCrypt.
  - `GET /api/auth/me` (authenticated, `200`) — Returns current `UserSummary`.
- **Decks (`/api/decks`)**
  - `GET /api/decks` (`Pageable`, default `size=20, sort=updatedAt,desc`) — Returns user's decks with `totalCards` & `dueTodayCards`.
  - `GET /api/decks/{deckId}` — Owner-checked deck summary (`403` if another user, `404` if missing).
  - `POST /api/decks` (`201`) — Duplicate deck name per user returns `409 Conflict`.
  - `PUT /api/decks/{deckId}` (`200`) — Updates name/description with duplicate check.
  - `DELETE /api/decks/{deckId}` (`204`) — Deletes deck and cascades cards/logs.
- **Cards (`/api/decks/{deckId}/cards`)**
  - `GET /api/decks/{deckId}/cards` — Supports `search`, `boxNumber` (`1..4`, else `400`), `dueOnly`, and pagination.
  - `GET /api/decks/{deckId}/cards/{cardId}` — Owner + deck membership check.
  - `POST /api/decks/{deckId}/cards` (`201`) — Starts in **Box 1**, `nextReviewDate = today` (immediately due).
  - `PUT /api/decks/{deckId}/cards/{cardId}` (`200`) — Updates `frontText`, `backText`, `tags`.
  - `DELETE /api/decks/{deckId}/cards/{cardId}` (`204`) — Deletes card.
  - `POST /api/decks/{deckId}/cards/import` (`multipart/form-data`, `file`, max 2MB) — `CsvCardParser` strips UTF-8 BOM, auto-detects headers (`front,back[,tags]` or `question,answer`), collects per-line errors without aborting valid rows.
- **Study (`/api`)**
  - `GET /api/decks/{deckId}/study/due` — Cards with `next_review_date <= today`.
  - `POST /api/cards/{cardId}/review` — Rating `AGAIN | GOOD | EASY`:
    - Box intervals: `Box 1 = 1d`, `Box 2 = 3d`, `Box 3 = 7d`, `Box 4 = 14d`.
    - `AGAIN` -> resets to Box 1 (`+1d`), increments `lapseCount`.
    - `GOOD` -> `min(box + 1, 4)`.
    - `EASY` -> `min(box + 2, 4)`.
- **Statistics (`/api/stats`)**
  - `GET /api/stats?deckId=&days=14` (`days` validated `1..90`) — Returns `cardsPerBox`, `dailyReviews`, `overallAccuracyPercent` (`(GOOD + EASY) / total`), and `currentStreakDays`.
- **Admin (`/api/admin`)**
  - `GET /api/admin/overview` (`ROLE_ADMIN` enforced in `SecurityConfig` and `@PreAuthorize`) — Aggregate counts (`totalUsers`, `totalDecks`, `totalCards`, `totalReviews`).

All errors use `GlobalExceptionHandler` -> `ApiErrorResponse(timestamp, status, error, message, path, fieldErrors)`.

---

## 4. Frontend Routes & Components (`frontend/src/`)
- `/login` (`AuthPage.jsx`) — Login/Register tabs, client-side validation, demo quick-fill buttons.
- `/decks` (`DecksPage.jsx`) — Paginated deck grid, due badges, `DeckModal.jsx` create/edit, delete confirm.
- `/decks/:deckId` (`DeckDetailPage.jsx`) — Search, Leitner box filter, due-only checkbox, `CardModal.jsx`, `CsvImportModal.jsx`.
- `/decks/:deckId/study` (`StudyPage.jsx`) — Due queue, reveal answer (`Space`), ratings `1`/`2`/`3`, next-interval previews, session summary.
- `/stats` (`StatsPage.jsx`) — Deck & day-range filters, box distribution, daily review bars, streak card.
- `/admin` (`AdminPage.jsx`) — `ROLE_ADMIN` guarded route showing system-wide totals.

---

## 5. Existing Test Coverage & Gaps
- **Backend (`30` tests passing)**:
  - `LeitnerSchedulerServiceTest` (16), `StudyServiceTest` (4), `CsvCardParserTest` (3), `DeckServiceTest` (2), `StatsServiceTest` (2), `FlashcardsApiIntegrationTest` (3).
- **Frontend (`1` test passing)**:
  - `AuthPage.test.jsx` (1 test).
- **Identified Gaps**:
  1. No dedicated controller slice tests for `AuthController`, `DeckController`, `CardController`, `StudyController`, `StatsController`, `AdminController`.
  2. No dedicated unit tests for `AuthService`, `CardService`, `AdminService`, `JwtService`.
  3. Frontend pages (`DecksPage`, `DeckDetailPage`, `StudyPage`, `StatsPage`, `AdminPage`) and modals (`DeckModal`, `CardModal`, `CsvImportModal`) lack Vitest specs.
  4. No automated live HTTP E2E regression suite runnable independently against a running server (addressed by `run_api_e2e_suite` in the Java MCP server).
