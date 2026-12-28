
CREATE TABLE users (
                       id UUID PRIMARY KEY,

                       full_name VARCHAR(100) NOT NULL,

                       username VARCHAR(20) NOT NULL UNIQUE,

                       email VARCHAR(255) NOT NULL UNIQUE,

                       password VARCHAR(255) NOT NULL,

                       is_verified BOOLEAN NOT NULL DEFAULT FALSE,

                       is_blocked BOOLEAN NOT NULL DEFAULT FALSE,

                       profile_picture TEXT,

                       games_played BIGINT NOT NULL DEFAULT 0,

                       reviews_posted BIGINT NOT NULL DEFAULT 0,

                       created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                       updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                       CONSTRAINT chk_username_length
                           CHECK (char_length(username) BETWEEN 3 AND 20),

                       CONSTRAINT chk_username_format
                           CHECK (username ~ '^[a-z0-9_]+$'),

    CONSTRAINT chk_games_played
        CHECK (games_played >= 0),

    CONSTRAINT chk_reviews_posted
        CHECK (reviews_posted >= 0)
);
