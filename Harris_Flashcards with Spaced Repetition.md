# Task: Flashcards with Spaced Repetition (like Anki lite)

**Stack:** React.js, Spring Boot, PostgreSQL  
**Objective:** Learn facts efficiently by reviewing cards at increasing intervals.

## Must-have

- Create decks and cards (front and back text). Edit, delete and search cards.
- Study session: show only cards that are due. The user reveals the answer and rates it Again, Good or Easy.
- Implement a simple Leitner box schedule (for example reviews after 1, 3, 7 and 14 days). A wrong answer sends the card back to the first box. Document your scheduling rules.
- Each deck shows the number of cards due today and the total.
- Stats: cards reviewed per day, accuracy and cards in each box.
- CSV import of cards into a deck.

**Stretch:** card tags, study streak, images on cards.  
**Designed to test:** scheduling logic, date handling, session flow in the UI, aggregation.  
**Task-specific evaluation:** the due-date calculation and the unit tests for the scheduler.

---

## General Instructions

### A1. Purpose

This assignment lets us see how you design, build and explain a complete full-stack feature on your own. We care more about working, correct behaviour and clean, understandable code than about a long list of half-finished features.

### A2. Technology Stack

| Layer | Requirement |
| --- | --- |
| Frontend | React.js 18 or later (Vite or Create React App). Functional components and hooks. Any UI library is allowed (Material UI, Ant Design, Tailwind, etc.) |
| Backend | Spring Boot 3.x with Java 17 or later. REST APIs. Maven or Gradle |
| Database | PostgreSQL 14 or later. Schema created through Flyway or Liquibase migrations |
| Auth | JWT-based register and login with BCrypt password hashing (Spring Security) |
| Testing | JUnit 5 with Mockito for the backend. Optional: React Testing Library |
| Optional | Docker Compose to run the app and database, Swagger/OpenAPI documentation |

### A3. Common Requirements (apply to every task)

1. **Authentication.** Users can register and log in. Protect all private APIs. Where a task defines roles, enforce them on the server, not only in the UI.
2. **Database.** Design your own schema with primary keys, foreign keys, constraints (unique, not null) and indexes on columns used for search and filtering. Deliver migrations, not hand-run SQL.
3. **API design.** Layered structure (controller, service, repository), DTOs instead of exposing entities, correct HTTP methods and status codes, and pagination on list endpoints that can grow.
4. **Validation and errors.** Validate all input on the server. Use a global exception handler that returns a consistent JSON error body (400, 401, 403, 404, 409, 500).
5. **Frontend.** Clear component structure, form validation, and visible loading, empty and error states. The app must keep working after a page refresh (no losing the session).
6. **Security basics.** No secrets committed, passwords never returned by the API, and users can access only the data they are allowed to see.
7. **Testing.** At least 3 meaningful backend tests covering the core business rule of your task, including at least one negative case.
8. **Data.** Do not rely on any data we provide. Create your own sample data (a seed migration or script) so a reviewer can see the app working in minutes.

### A4. Deadline and Effort

- Submit within **2 days (48 hours)** of receiving the assignment.
- You are not expected to work full days. Plan for roughly **6 to 10 focused hours** in total.
- Prioritize the **must-have** scope. Stretch items are optional and only worth doing after the core is solid.
- If you run out of time, submit what works and describe in the README what is incomplete. A smaller working solution beats a larger broken one.

### A5. Submission Guidelines

Submit a **GitHub repository** (private is fine; invite the reviewer we name in the assignment email) or a zip file if GitHub is not possible. The repository must contain:

1. `/backend` and `/frontend` folders with complete source code.
2. `README.md` covering:
   - Prerequisites and exact steps to run the database, backend and frontend
   - Environment variables (provide `.env.example`; never commit real secrets)
   - Default test accounts for each role
   - Overview of the API (Swagger link or a Postman collection is welcome)
   - Database design summary (ERD image or a short table list with relationships)
   - Assumptions you made where the requirements were open
   - Key design decisions
   - What you would improve with more time
   - **AI tool usage declaration:** state whether you used AI assistants and for what. You may use them, but you must be able to explain every part of your code.
3. Flyway or Liquibase migration scripts.
4. Tests, with the command to run them.
5. Git history with meaningful commits (please do not submit a single commit with everything).
6. Optional: `docker-compose.yml`, screenshots or a 2 to 3 minute screen recording.

**Clarifications:** if something is unclear, email us within the first 24 hours. If you do not hear back, make a reasonable assumption and write it in the README.  
**Review call:** shortlisted submissions are followed by a 30-minute call where you walk through your work and make a small live change to your own code.

### A6. Evaluation Criteria

Your submission is scored out of 100.

| Area | Weight | What we look for |
| --- | --- | --- |
| Functionality and correctness | 30 | Must-have scope works end to end; business rules and common edge cases are handled |
| Backend design and API quality | 15 | Clean layering, DTOs, status codes, validation, error handling |
| Database design | 15 | Sensible schema, constraints, indexes, migrations, efficient queries |
| Frontend quality and UX | 15 | Component structure, state handling, form validation, loading and error states, usability |
| Testing | 10 | Meaningful tests, including negative cases |
| Code quality and documentation | 10 | Readability, naming, structure, README clarity, commit history |
| Security basics | 5 | Password hashing, JWT handling, server-side authorization |
