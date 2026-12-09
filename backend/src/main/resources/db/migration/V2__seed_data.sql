-- V2: Sample seed data for immediate evaluation
-- Default accounts:
--   USER  -> learner@flashcards.dev / Password123!
--   ADMIN -> admin@flashcards.dev   / Admin123!

INSERT INTO users (username, email, password_hash, role) VALUES
    ('learner', 'learner@flashcards.dev', '$2a$10$xTC7oJHH/2YX8MAh0/O7m.IXE9QLkgN6JbG4bTRwYlk0UoQT.Cj4u', 'USER'),
    ('admin',   'admin@flashcards.dev',   '$2a$10$PpP/y6VYqITmlJA1W.EAe.OHelXiDPhxZaKGTESRgCsa4asiu8GPi', 'ADMIN');

INSERT INTO decks (user_id, name, description) VALUES
    ((SELECT id FROM users WHERE email = 'learner@flashcards.dev'),
     'Java & Spring Boot',
     'Core Java, Spring Security, JPA, and REST API concepts'),
    ((SELECT id FROM users WHERE email = 'learner@flashcards.dev'),
     'MySQL & Indexing',
     'Relational database modeling, constraints, and query performance'),
    ((SELECT id FROM users WHERE email = 'admin@flashcards.dev'),
     'System Design Basics',
     'Caching, pagination, idempotency, and distributed systems');

-- Deck 1 cards (mix of due today and scheduled across Boxes 1..4)
INSERT INTO cards (deck_id, front_text, back_text, tags, box_number, next_review_date, review_count, lapse_count) VALUES
    ((SELECT id FROM decks WHERE name = 'Java & Spring Boot'),
     'What HTTP status code should a global exception handler return for a duplicate unique resource?',
     '409 Conflict',
     'http,rest', 1, CURRENT_DATE, 1, 1),
    ((SELECT id FROM decks WHERE name = 'Java & Spring Boot'),
     'Which Spring Security component validates JWT tokens on incoming HTTP requests?',
     'A OncePerRequestFilter (JwtAuthenticationFilter) placed before UsernamePasswordAuthenticationFilter.',
     'security,jwt', 1, CURRENT_DATE, 0, 0),
    ((SELECT id FROM decks WHERE name = 'Java & Spring Boot'),
     'Why expose DTO records instead of JPA entities from REST controllers?',
     'To decouple API contracts from persistence schema, prevent accidental lazy-loading/serialization loops, and avoid leaking sensitive fields.',
     'architecture,spring', 2, CURRENT_DATE, 2, 0),
    ((SELECT id FROM decks WHERE name = 'Java & Spring Boot'),
     'What does @Transactional(readOnly = true) optimize in Spring + Hibernate?',
     'Skips dirty-checking snapshots on managed entities and hints read-only mode to the JDBC driver.',
     'jpa,performance', 3, TIMESTAMPADD(DAY, 5, CURRENT_DATE), 3, 0),
    ((SELECT id FROM decks WHERE name = 'Java & Spring Boot'),
     'What is the purpose of BCryptPasswordEncoder?',
     'Hashes passwords with a random salt and configurable work factor to resist brute-force and rainbow table attacks.',
     'security,auth', 4, TIMESTAMPADD(DAY, 10, CURRENT_DATE), 5, 0);

-- Deck 2 cards
INSERT INTO cards (deck_id, front_text, back_text, tags, box_number, next_review_date, review_count, lapse_count) VALUES
    ((SELECT id FROM decks WHERE name = 'MySQL & Indexing'),
     'Why create a composite index on (deck_id, next_review_date)?',
     'It speeds up finding due cards for a specific deck without scanning all cards in the table.',
     'mysql,indexing', 1, CURRENT_DATE, 0, 0),
    ((SELECT id FROM decks WHERE name = 'MySQL & Indexing'),
     'What does ON DELETE CASCADE do on a foreign key?',
     'Automatically deletes child rows when the referenced parent row is deleted.',
     'mysql,schema', 2, CURRENT_DATE, 1, 0),
    ((SELECT id FROM decks WHERE name = 'MySQL & Indexing'),
     'Why deliver schema changes via Flyway migrations instead of ddl-auto=update?',
     'Migrations are versioned, repeatable, reviewable, and safe for production rollouts.',
     'flyway,migrations', 3, TIMESTAMPADD(DAY, 4, CURRENT_DATE), 2, 0);

-- Deck 3 cards (admin user)
INSERT INTO cards (deck_id, front_text, back_text, tags, box_number, next_review_date, review_count, lapse_count) VALUES
    ((SELECT id FROM decks WHERE name = 'System Design Basics'),
     'Why paginate list endpoints that can grow unbounded?',
     'Bounds memory usage, query latency, and payload size as the dataset scales.',
     'api,scalability', 1, CURRENT_DATE, 0, 0);

-- Seed historical review logs for learner so Stats shows daily reviews, accuracy, and streak immediately
INSERT INTO review_logs (user_id, deck_id, card_id, rating, previous_box, new_box, interval_days, reviewed_date, reviewed_at) VALUES
    ((SELECT id FROM users WHERE email = 'learner@flashcards.dev'),
     (SELECT id FROM decks WHERE name = 'Java & Spring Boot'),
     (SELECT id FROM cards WHERE front_text LIKE 'What is the purpose of BCryptPasswordEncoder%'),
     'GOOD', 3, 4, 14, TIMESTAMPADD(DAY, -3, CURRENT_DATE), CURRENT_TIMESTAMP),
    ((SELECT id FROM users WHERE email = 'learner@flashcards.dev'),
     (SELECT id FROM decks WHERE name = 'Java & Spring Boot'),
     (SELECT id FROM cards WHERE front_text LIKE 'What does @Transactional%'),
     'GOOD', 2, 3, 7, TIMESTAMPADD(DAY, -2, CURRENT_DATE), CURRENT_TIMESTAMP),
    ((SELECT id FROM users WHERE email = 'learner@flashcards.dev'),
     (SELECT id FROM decks WHERE name = 'Java & Spring Boot'),
     (SELECT id FROM cards WHERE front_text LIKE 'What HTTP status code should a global exception handler%'),
     'AGAIN', 2, 1, 1, TIMESTAMPADD(DAY, -1, CURRENT_DATE), CURRENT_TIMESTAMP),
    ((SELECT id FROM users WHERE email = 'learner@flashcards.dev'),
     (SELECT id FROM decks WHERE name = 'Java & Spring Boot'),
     (SELECT id FROM cards WHERE front_text LIKE 'Why expose DTO records%'),
     'GOOD', 1, 2, 3, TIMESTAMPADD(DAY, -1, CURRENT_DATE), CURRENT_TIMESTAMP),
    ((SELECT id FROM users WHERE email = 'learner@flashcards.dev'),
     (SELECT id FROM decks WHERE name = 'MySQL & Indexing'),
     (SELECT id FROM cards WHERE front_text LIKE 'Why deliver schema changes via Flyway%'),
     'EASY', 1, 3, 7, CURRENT_DATE, CURRENT_TIMESTAMP);
