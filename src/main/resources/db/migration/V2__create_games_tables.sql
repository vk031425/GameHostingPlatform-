
-- ==========================================
-- MAIN GAMES TABLE
-- ==========================================

CREATE TABLE games (
                       id UUID PRIMARY KEY,

    -- Basic information
                       title VARCHAR(255) NOT NULL,
                       slug VARCHAR(255) NOT NULL UNIQUE,
                       description VARCHAR(5000) NOT NULL DEFAULT '',
                       short_description VARCHAR(200),

    -- Media
                       thumbnail_url TEXT,
                       trailer_url TEXT,

    -- Developer
                       developer_id UUID NOT NULL,

    -- Distribution
                       distribution_type VARCHAR(20) NOT NULL,
                       build_file_key TEXT,
                       build_file_size BIGINT,
                       build_uploaded_at TIMESTAMP,

                       version VARCHAR(100) NOT NULL,
                       web_entry TEXT,

    -- System requirements
                       system_requirements TEXT,

    -- Monetization
                       is_premium BOOLEAN NOT NULL DEFAULT FALSE,
                       price NUMERIC(12, 2) NOT NULL DEFAULT 0,

    -- Statistics
                       views BIGINT NOT NULL DEFAULT 0,
                       rating NUMERIC(2, 1) NOT NULL DEFAULT 0,
                       plays BIGINT NOT NULL DEFAULT 0,
                       downloads BIGINT NOT NULL DEFAULT 0,
                       revenue NUMERIC(14, 2) NOT NULL DEFAULT 0,
                       favorites_count BIGINT NOT NULL DEFAULT 0,

    -- Moderation
                       status VARCHAR(20) NOT NULL DEFAULT 'pending',
                       is_featured BOOLEAN NOT NULL DEFAULT FALSE,
                       is_trending BOOLEAN NOT NULL DEFAULT FALSE,

    -- Timestamps
                       created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                       updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    -- Foreign key
                       CONSTRAINT fk_games_developer
                           FOREIGN KEY (developer_id)
                               REFERENCES users(id),

    -- Constraints
                       CONSTRAINT chk_games_distribution_type
                           CHECK (distribution_type IN ('browser', 'download')),

                       CONSTRAINT chk_games_status
                           CHECK (status IN ('pending', 'approved', 'rejected')),

                       CONSTRAINT chk_games_price
                           CHECK (price >= 0),

                       CONSTRAINT chk_games_rating
                           CHECK (rating BETWEEN 0 AND 5),

                       CONSTRAINT chk_games_build_file_size
                           CHECK (build_file_size IS NULL OR build_file_size >= 0),

                       CONSTRAINT chk_games_statistics
                           CHECK (
                               views >= 0 AND
                               plays >= 0 AND
                               downloads >= 0 AND
                               revenue >= 0 AND
                               favorites_count >= 0
                               )
);


-- ==========================================
-- GAME CATEGORIES
-- ==========================================

CREATE TABLE game_categories (
                                 id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                 game_id UUID NOT NULL,
                                 category VARCHAR(100) NOT NULL,

                                 CONSTRAINT fk_game_categories_game
                                     FOREIGN KEY (game_id)
                                         REFERENCES games(id)
                                         ON DELETE CASCADE,

                                 CONSTRAINT uq_game_category
                                     UNIQUE (game_id, category)
);


-- ==========================================
-- GAME SCREENSHOTS
-- ==========================================

CREATE TABLE game_screenshots (
                                  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                  game_id UUID NOT NULL,
                                  image_url TEXT NOT NULL,
                                  display_order INTEGER NOT NULL DEFAULT 0,

                                  CONSTRAINT fk_game_screenshots_game
                                      FOREIGN KEY (game_id)
                                          REFERENCES games(id)
                                          ON DELETE CASCADE,

                                  CONSTRAINT chk_screenshot_order
                                      CHECK (display_order >= 0)
);


-- ==========================================
-- SUPPORTED OPERATING SYSTEMS
-- ==========================================

CREATE TABLE game_supported_os (
                                   id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                   game_id UUID NOT NULL,
                                   operating_system VARCHAR(20) NOT NULL,

                                   CONSTRAINT fk_game_supported_os_game
                                       FOREIGN KEY (game_id)
                                           REFERENCES games(id)
                                           ON DELETE CASCADE,

                                   CONSTRAINT chk_supported_os
                                       CHECK (operating_system IN ('Windows', 'Mac', 'Linux')),

                                   CONSTRAINT uq_game_supported_os
                                       UNIQUE (game_id, operating_system)
);


-- ==========================================
-- INDIVIDUAL USER RATINGS
-- ==========================================

CREATE TABLE game_user_ratings (
                                   id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                   game_id UUID NOT NULL,
                                   user_id UUID NOT NULL,
                                   rating SMALLINT NOT NULL,

                                   CONSTRAINT fk_game_user_ratings_game
                                       FOREIGN KEY (game_id)
                                           REFERENCES games(id)
                                           ON DELETE CASCADE,

                                   CONSTRAINT fk_game_user_ratings_user
                                       FOREIGN KEY (user_id)
                                           REFERENCES users(id),

                                   CONSTRAINT chk_user_game_rating
                                       CHECK (rating BETWEEN 1 AND 5),

                                   CONSTRAINT uq_game_user_rating
                                       UNIQUE (game_id, user_id)
);


-- ==========================================
-- INDEXES
-- ==========================================

CREATE INDEX idx_games_developer_id
    ON games(developer_id);

CREATE INDEX idx_games_status
    ON games(status);

CREATE INDEX idx_games_created_at
    ON games(created_at);

CREATE INDEX idx_game_user_ratings_user_id
    ON game_user_ratings(user_id);
