
-- ==========================================
-- COMMENTS
-- ==========================================

CREATE TABLE comments (
                          id UUID PRIMARY KEY,

                          game_id UUID NOT NULL,
                          user_id UUID NOT NULL,
                          parent_id UUID,

                          content VARCHAR(500) NOT NULL,

                          is_edited BOOLEAN NOT NULL DEFAULT FALSE,
                          is_deleted BOOLEAN NOT NULL DEFAULT FALSE,

                          created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                          updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                          CONSTRAINT fk_comments_game
                              FOREIGN KEY (game_id)
                                  REFERENCES games(id)
                                  ON DELETE CASCADE,

                          CONSTRAINT fk_comments_user
                              FOREIGN KEY (user_id)
                                  REFERENCES users(id),

                          CONSTRAINT fk_comments_parent
                              FOREIGN KEY (parent_id)
                                  REFERENCES comments(id)
                                  ON DELETE CASCADE,

                          CONSTRAINT chk_comment_content
                              CHECK (char_length(trim(content)) BETWEEN 1 AND 500)
);


-- ==========================================
-- COMMENT LIKES
-- ==========================================

CREATE TABLE comment_likes (
                               id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

                               comment_id UUID NOT NULL,
                               user_id UUID NOT NULL,

                               created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                               CONSTRAINT fk_comment_likes_comment
                                   FOREIGN KEY (comment_id)
                                       REFERENCES comments(id)
                                       ON DELETE CASCADE,

                               CONSTRAINT fk_comment_likes_user
                                   FOREIGN KEY (user_id)
                                       REFERENCES users(id),

                               CONSTRAINT uq_comment_like
                                   UNIQUE (comment_id, user_id)
);


-- ==========================================
-- COMMENT REPORTS
-- ==========================================

CREATE TABLE comment_reports (
                                 id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

                                 comment_id UUID NOT NULL,
                                 user_id UUID NOT NULL,
                                 reason TEXT,

                                 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                 CONSTRAINT fk_comment_reports_comment
                                     FOREIGN KEY (comment_id)
                                         REFERENCES comments(id)
                                         ON DELETE CASCADE,

                                 CONSTRAINT fk_comment_reports_user
                                     FOREIGN KEY (user_id)
                                         REFERENCES users(id),

                                 CONSTRAINT uq_comment_report
                                     UNIQUE (comment_id, user_id)
);


-- ==========================================
-- INDEXES
-- ==========================================

CREATE INDEX idx_comments_game_id
    ON comments(game_id);

CREATE INDEX idx_comments_user_id
    ON comments(user_id);

CREATE INDEX idx_comments_parent_id
    ON comments(parent_id);

CREATE INDEX idx_comments_created_at
    ON comments(created_at);

CREATE INDEX idx_comment_likes_user_id
    ON comment_likes(user_id);

CREATE INDEX idx_comment_reports_user_id
    ON comment_reports(user_id);
