# Flashcards with Spaced Repetition (LeitnerCards)

A full-stack spaced repetition flashcard application built with **React 18 (Vite)**, **Spring Boot 3 (Java 17+)**, and **MySQL 8.4** using **Flyway** migrations and stateless **JWT** authentication.

---

## Features Implemented

### Core Must-Have Scope
- **Authentication & Role Enforcement:** JWT-based registration and login with BCrypt password hashing (`USER` and `ADMIN` roles enforced server-side).
- **Deck & Card Management:** Create, edit, and delete decks and cards (front text, back text, optional comma-separated tags). Search cards by front, back, or tags, and filter by Leitner box or due status with server-side pagination.
- **Deck Counters:** Each deck displays the number of cards **due today** and **total cards**.
- **Study Session Flow:** Shows only cards due on or before today (`next_review_date <= today`). Supports revealing the answer and rating each card **Again**, **Good**, or **Easy** (with keyboard shortcuts `Space`, `1`, `2`, `3` and next-interval previews).
- **Leitner Box Scheduler:** 4-box schedule (`1`, `3`, `7`, `14` days) with documented rules and unit tests.
- **Learning Statistics:** Cards reviewed per day, review accuracy (`Good` + `Easy` / total reviews), cards in each Leitner box, and current consecutive-day study streak (stretch feature).
- **CSV Import:** Upload a UTF-8 CSV file (`front,back[,tags]`) into any owned deck with line-by-line validation and an import summary report (`importedCount`, `skippedCount`, `errors`).

### Stretch & Extras
- **Card Tags** (`tags` column, searchable & displayed as badges)
- **Study Streak** (consecutive active review days computed from `review_logs`)
- **Swagger / OpenAPI UI** (`/swagger-ui.html`)
- **Docker Compose** (`mysql`, `backend`, `frontend`)

---

## Leitner Box Scheduling Rules

Every newly created or CSV-imported card starts in **Box 1** with `next_review_date = today` (immediately due for study).

| Box | Review Interval |
| --- | --- |
| Box 1 | 1 day |
| Box 2 | 3 days |
| Box 3 | 7 days |
| Box 4 | 14 days |

When a user reviews a card on `reviewDate` and selects a rating:
- **Again (Wrong / Forgot):** Resets the card back to **Box 1** (`next_review_date = reviewDate + 1 day`) and increments `lapse_count`.
- **Good:** Advances the card by **+1 box**, capped at Box 4 (`min(currentBox + 1, 4)`), and schedules `next_review_date = reviewDate + interval(newBox)` (i.e., Box 1→2 = 3d, 2→3 = 7d, 3→4 = 14d, 4→4 = 14d).
- **Easy:** Advances the card by **+2 boxes**, capped at Box 4 (`min(currentBox + 2, 4)`), and schedules `next_review_date = reviewDate + interval(newBox)` (i.e., Box 1→3 = 7d, 2→4 = 14d, 3→4 = 14d, 4→4 = 14d).

---

## Prerequisites & Setup

### Option 1: Run Everything with Docker Compose (Recommended)
1. Ensure **Docker** and **Docker Compose** are installed.
2. Copy the environment template:
   ```bash
   cp .env.example .env
   ```
   Update `JWT_SECRET` and database credentials in `.env` if desired (never commit `.env`).
3. Start all services:
   ```bash
   docker compose up --build
   ```
4. Access the application:
   - **Frontend:** `http://localhost:5173`
   - **Backend API:** `http://localhost:8080/api`
   - **Swagger UI:** `http://localhost:8080/swagger-ui.html`

### Option 2: Run Manually (Local Database, Backend, Frontend)

#### Prerequisites
- Java 17 or later (JDK)
- Maven 3.9+
- Node.js 18+ and npm
- MySQL 8.0.16+ (or Docker Compose)

#### 1. Start MySQL
Create a database and user matching `.env.example`:
```sql
CREATE DATABASE flashcards_db;
CREATE USER 'flashcards_user'@'%' IDENTIFIED BY 'change_me_local_db_password';
GRANT ALL PRIVILEGES ON flashcards_db.* TO 'flashcards_user'@'%';
```
Or start only MySQL via Docker:
```bash
docker compose up -d mysql
```

#### 2. Run the Backend
```bash
cd backend
export SPRING_DATASOURCE_URL=jdbc:mysql://localhost:3306/flashcards_db
export SPRING_DATASOURCE_USERNAME=flashcards_user
export SPRING_DATASOURCE_PASSWORD=change_me_local_db_password
export JWT_SECRET=replace-with-a-secure-256-bit-secret-key-at-least-32-chars
mvn spring-boot:run
```
Flyway automatically runs `V1__init_schema.sql` and `V2__seed_data.sql` on startup.

#### 3. Run the Frontend
```bash
cd frontend
npm install
npm run dev
```
Open `http://localhost:5173` (Vite proxies `/api` requests to `http://localhost:8080`).

---

## Environment Variables

See [`.env.example`](.env.example) for the full template:

| Variable | Description | Default / Example |
| --- | --- | --- |
| `MYSQL_DATABASE` | MySQL database name | `flashcards_db` |
| `MYSQL_USER` | MySQL username | `flashcards_user` |
| `MYSQL_PASSWORD` | MySQL password | `change_me_local_db_password` |
| `MYSQL_ROOT_PASSWORD` | MySQL root password (Docker only) | `change_me_local_root_password` |
| `MYSQL_PORT` | Host port exposed for MySQL | `3306` |
| `SERVER_PORT` | Spring Boot HTTP port | `8080` |
| `SPRING_DATASOURCE_URL` | JDBC connection URL | `jdbc:mysql://localhost:3306/flashcards_db` |
| `SPRING_DATASOURCE_USERNAME` | JDBC username | `flashcards_user` |
| `SPRING_DATASOURCE_PASSWORD` | JDBC password | `change_me_local_db_password` |
| `JWT_SECRET` | HMAC-SHA256 signing secret (32+ chars) | `replace-with-a-secure...` |
| `JWT_EXPIRATION_MS` | Token lifetime in milliseconds | `86400000` (24 hours) |
| `CORS_ALLOWED_ORIGINS` | Comma-separated allowed CORS origins | `http://localhost:5173,http://localhost:3000` |
| `VITE_API_BASE_URL` | Base API URL compiled into frontend | `http://localhost:8080/api` |

---

## Default Test Accounts (Seeded via Flyway `V2__seed_data.sql`)

| Role | Email | Password | Seeded Content |
| --- | --- | --- | --- |
| `USER` | `learner@flashcards.dev` | `Password123!` | 2 decks (*Java & Spring Boot*, *MySQL & Indexing*), 8 cards across Boxes 1–4, 5 historical review logs |
| `ADMIN` | `admin@flashcards.dev` | `Admin123!` | 1 deck (*System Design Basics*), access to `/api/admin/overview` |

---

## API Overview

Interactive OpenAPI documentation is available at **`http://localhost:8080/swagger-ui.html`** (`/v3/api-docs`).

| Group | Method & Path | Description | Auth / Role |
| --- | --- | --- | --- |
| Auth | `POST /api/auth/register` | Register a new `USER` account | Public |
| Auth | `POST /api/auth/login` | Authenticate and receive JWT | Public |
| Auth | `GET /api/auth/me` | Get authenticated user profile | Authenticated |
| Decks | `GET /api/decks?page=0&size=20` | List user's decks with `totalCards` & `dueTodayCards` | Authenticated |
| Decks | `POST /api/decks` | Create a deck (`201`) | Authenticated |
| Decks | `GET /api/decks/{deckId}` | Get deck summary | Owner only |
| Decks | `PUT /api/decks/{deckId}` | Update deck name/description | Owner only |
| Decks | `DELETE /api/decks/{deckId}` | Delete deck and cascade cards (`204`) | Owner only |
| Cards | `GET /api/decks/{deckId}/cards` | Search/filter/paginate cards (`search`, `boxNumber`, `dueOnly`) | Owner only |
| Cards | `POST /api/decks/{deckId}/cards` | Create a card (`201`) | Owner only |
| Cards | `GET /api/decks/{deckId}/cards/{cardId}` | Get single card | Owner only |
| Cards | `PUT /api/decks/{deckId}/cards/{cardId}` | Update card text/tags | Owner only |
| Cards | `DELETE /api/decks/{deckId}/cards/{cardId}` | Delete card (`204`) | Owner only |
| Cards | `POST /api/decks/{deckId}/cards/import` | Multipart CSV import (`file`) | Owner only |
| Study | `GET /api/decks/{deckId}/study/due` | Get due cards for study (`next_review_date <= today`) | Owner only |
| Study | `POST /api/cards/{cardId}/review` | Submit rating (`AGAIN`, `GOOD`, `EASY`) | Owner only |
| Stats | `GET /api/stats?deckId=&days=14` | Daily reviews, accuracy, box distribution, streak | Authenticated |
| Admin | `GET /api/admin/overview` | Aggregate system counts | `ROLE_ADMIN` |

All errors return a consistent JSON body (`ApiErrorResponse`):
```json
{
  "timestamp": "2026-12-08T07:45:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/decks/1/cards",
  "fieldErrors": {
    "frontText": "Front text is required"
  }
}
```

---

## Database Design Summary

Migrations live in `backend/src/main/resources/db/migration/`:
- `V1__init_schema.sql`: Schema, foreign keys, `UNIQUE` and `CHECK` constraints, and query indexes.
- `V2__seed_data.sql`: Sample users, decks, cards, and review history.

```mermaid
erDiagram
    USERS ||--o{ DECKS : owns
    DECKS ||--o{ CARDS : contains
    USERS ||--o{ REVIEW_LOGS : records
    DECKS ||--o{ REVIEW_LOGS : groups
    CARDS ||--o{ REVIEW_LOGS : tracks

    USERS {
        bigint id PK
        varchar username UK
        varchar email UK
        varchar password_hash
        varchar role
        timestamp created_at
    }
    DECKS {
        bigint id PK
        bigint user_id FK
        varchar name
        varchar description
        timestamp created_at
        timestamp updated_at
    }
    CARDS {
        bigint id PK
        bigint deck_id FK
        varchar front_text
        varchar back_text
        varchar tags
        int box_number
        date next_review_date
        timestamp last_reviewed_at
        int review_count
        int lapse_count
    }
    REVIEW_LOGS {
        bigint id PK
        bigint user_id FK
        bigint deck_id FK
        bigint card_id FK
        varchar rating
        int previous_box
        int new_box
        int interval_days
        date reviewed_date
        timestamp reviewed_at
    }
```

Key indexes:
- `idx_decks_user_id` on `decks(user_id)`
- `idx_cards_deck_due` on `cards(deck_id, next_review_date)` for fast due-count and study queue queries
- `idx_cards_deck_box` on `cards(deck_id, box_number)` for box filtering and stats aggregation
- `idx_cards_front_text` on `cards(front_text)`
- `idx_review_logs_user_date` on `review_logs(user_id, reviewed_date)` for daily stats and streak queries

---

## Running Tests

### Backend (JUnit 5, Mockito, Spring Boot MockMvc + H2)
```bash
cd backend
mvn test
```
Tests cover:
- `LeitnerSchedulerServiceTest`: All Box 1–4 transitions for `AGAIN`, `GOOD`, `EASY`, due-date boundaries, interval previews, and negative validation cases (invalid box numbers, null rating/date).
- `CsvCardParserTest`: Quoted fields, UTF-8 BOM, header detection, per-line error collection, and null stream error handling.
- `StudyServiceTest`, `DeckServiceTest`, `StatsServiceTest`: Service business rules, `Clock`-deterministic date calculations, duplicate deck conflict (`409`), ownership violation (`403`), and invalid parameters (`400`).
- `FlashcardsApiIntegrationTest`: End-to-end authentication, role enforcement (`401`/`403`), Flyway seed verification, CSV import, study review updates, and stats aggregation.

### Frontend (Vitest + React Testing Library)
```bash
cd frontend
npm test
```

---

## Key Design Decisions & Assumptions

1. **Due-Date Semantics (`LocalDate` + `Clock`):** Due dates are stored as calendar `DATE` (`LocalDate`) rather than exact timestamps so cards become due at the start of their scheduled day without sub-day timezone drift. A Spring `Clock` bean is injected into date-sensitive services for deterministic unit testing.
2. **Leitner Box Range (1–4):** Newly created or imported cards start in Box 1 and are immediately due today (`next_review_date = today`), so a user can study immediately after adding or importing cards. Rating `AGAIN` moves the card back to Box 1 and schedules it for `today + 1 day` so the current study queue completes cleanly.
3. **Server-Side Ownership & Role Checks:** Decks and cards verify `deck.user.id == authenticatedUser.id` on every request (`403 Forbidden` if owned by another user, `404 Not Found` if missing). Admin metrics are protected both in `SecurityConfig` and via `@PreAuthorize("hasRole('ADMIN')")`.
4. **CSV Import Resilience:** Uses Apache Commons CSV to handle quoted fields and commas safely. Header rows (`front,back[,tags]` or `question,answer`) are auto-detected and skipped; invalid rows are reported with line numbers rather than failing valid rows in the batch.
5. **MySQL Flyway SQL:** Production migrations use MySQL `AUTO_INCREMENT` keys and MySQL date expressions. The integration suite runs those same migrations against H2 in MySQL compatibility mode.

---

## What Would Be Improved With More Time

- **Card Images:** S3 / local object storage upload for image-backed flashcards (stretch goal).
- **In-Session Re-Queue Option:** Toggle to optionally re-queue `AGAIN` cards within the same session before marking them for tomorrow.
- **Timezone-Aware User Preferences:** Store each user's IANA timezone so daily due rollovers and daily stats align with the user's local midnight.
- **Refresh Tokens & Token Revocation:** Short-lived access tokens paired with HttpOnly refresh tokens.
- **MySQL Testcontainers & Full E2E Playwright Suite:** Run integration tests against real MySQL containers and browser E2E tests in CI.

---

## AI Tool Usage Declaration

AI coding assistance (Antigravity) was used to scaffold project boilerplate, draft Flyway migrations, structure Spring Boot controllers/services/DTOs, generate React UI components, and write unit/integration test cases. All architecture choices, Leitner scheduling rules, SQL schema constraints, and test assertions were reviewed and verified against the project requirements.
