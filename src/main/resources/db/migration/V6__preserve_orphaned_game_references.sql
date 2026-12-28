
-- Preserve historical MongoDB references to games
-- that no longer exist in the games collection.

-- Comments
ALTER TABLE comments
    ALTER COLUMN game_id DROP NOT NULL;

ALTER TABLE comments
    ADD COLUMN legacy_game_id VARCHAR(24);

ALTER TABLE comments
    ADD CONSTRAINT chk_comments_game_reference
        CHECK (
            (game_id IS NOT NULL AND legacy_game_id IS NULL)
                OR
            (game_id IS NULL AND legacy_game_id IS NOT NULL)
            );


-- Purchases
ALTER TABLE purchases
    ALTER COLUMN game_id DROP NOT NULL;

ALTER TABLE purchases
    ADD COLUMN legacy_game_id VARCHAR(24);

ALTER TABLE purchases
    ADD CONSTRAINT chk_purchases_game_reference
        CHECK (
            (game_id IS NOT NULL AND legacy_game_id IS NULL)
                OR
            (game_id IS NULL AND legacy_game_id IS NOT NULL)
            );


-- User game collections
ALTER TABLE user_game_collections
    ALTER COLUMN game_id DROP NOT NULL;

ALTER TABLE user_game_collections
    ADD COLUMN legacy_game_id VARCHAR(24);

ALTER TABLE user_game_collections
    ADD CONSTRAINT chk_user_game_collections_game_reference
        CHECK (
            (game_id IS NOT NULL AND legacy_game_id IS NULL)
                OR
            (game_id IS NULL AND legacy_game_id IS NOT NULL)
            );
