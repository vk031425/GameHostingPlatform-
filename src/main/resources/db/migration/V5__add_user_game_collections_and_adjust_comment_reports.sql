-- V5: preserve the user's game collections and remove an unintended
-- one-report-per-user-per-comment restriction from the original design.

CREATE TABLE user_game_collections (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id UUID NOT NULL,
    game_id UUID NOT NULL,
    collection_type VARCHAR(30) NOT NULL,
    display_order INTEGER NOT NULL DEFAULT 0,

    CONSTRAINT fk_user_game_collections_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,

    CONSTRAINT fk_user_game_collections_game
        FOREIGN KEY (game_id) REFERENCES games(id) ON DELETE CASCADE,

    CONSTRAINT uq_user_game_collection_type
        UNIQUE (user_id, game_id, collection_type),

    CONSTRAINT chk_user_game_collection_type
        CHECK (collection_type IN ('RECENTLY_PLAYED', 'PURCHASED', 'FAVORITE', 'WISHLIST')),

    CONSTRAINT chk_user_game_collection_order
        CHECK (display_order >= 0)
);

CREATE INDEX idx_user_game_collections_game_id
    ON user_game_collections(game_id);

-- The original Mongoose schema did not impose maximum lengths on these
-- required string fields. Remove the arbitrary VARCHAR limits from V1.
ALTER TABLE users
    ALTER COLUMN full_name TYPE TEXT,
    ALTER COLUMN email TYPE TEXT,
    ALTER COLUMN password TYPE TEXT;

-- The original Mongoose schema did not restrict a user to one report
-- per comment. Drop the constraint introduced in V3.
ALTER TABLE comment_reports
    DROP CONSTRAINT IF EXISTS uq_comment_report;

-- In the original Mongoose report subdocument, report.user was optional.
ALTER TABLE comment_reports
    ALTER COLUMN user_id DROP NOT NULL;
