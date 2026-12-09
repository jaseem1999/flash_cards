-- V1: Initial schema for Flashcards with Spaced Repetition (Leitner box scheduler)

CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL,
    email VARCHAR(120) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_users_username UNIQUE (username),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT chk_users_role CHECK (role IN ('USER', 'ADMIN'))
);

CREATE TABLE decks (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_decks_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uq_decks_user_name UNIQUE (user_id, name)
);

CREATE INDEX idx_decks_user_id ON decks (user_id);

CREATE TABLE cards (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    deck_id BIGINT NOT NULL,
    front_text VARCHAR(2000) NOT NULL,
    back_text VARCHAR(2000) NOT NULL,
    tags VARCHAR(255),
    box_number INTEGER NOT NULL DEFAULT 1,
    next_review_date DATE NOT NULL,
    last_reviewed_at TIMESTAMP,
    review_count INTEGER NOT NULL DEFAULT 0,
    lapse_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cards_deck FOREIGN KEY (deck_id) REFERENCES decks (id) ON DELETE CASCADE,
    CONSTRAINT chk_cards_box_number CHECK (box_number BETWEEN 1 AND 4)
);

CREATE INDEX idx_cards_deck_due ON cards (deck_id, next_review_date);
CREATE INDEX idx_cards_deck_box ON cards (deck_id, box_number);
CREATE TABLE review_logs (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    deck_id BIGINT NOT NULL,
    card_id BIGINT NOT NULL,
    rating VARCHAR(10) NOT NULL,
    previous_box INTEGER NOT NULL,
    new_box INTEGER NOT NULL,
    interval_days INTEGER NOT NULL,
    reviewed_date DATE NOT NULL,
    reviewed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_review_logs_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_review_logs_deck FOREIGN KEY (deck_id) REFERENCES decks (id) ON DELETE CASCADE,
    CONSTRAINT fk_review_logs_card FOREIGN KEY (card_id) REFERENCES cards (id) ON DELETE CASCADE,
    CONSTRAINT chk_review_logs_rating CHECK (rating IN ('AGAIN', 'GOOD', 'EASY')),
    CONSTRAINT chk_review_logs_prev_box CHECK (previous_box BETWEEN 1 AND 4),
    CONSTRAINT chk_review_logs_new_box CHECK (new_box BETWEEN 1 AND 4)
);

CREATE INDEX idx_review_logs_user_date ON review_logs (user_id, reviewed_date);
CREATE INDEX idx_review_logs_deck_date ON review_logs (deck_id, reviewed_date);
CREATE INDEX idx_review_logs_card_id ON review_logs (card_id);
