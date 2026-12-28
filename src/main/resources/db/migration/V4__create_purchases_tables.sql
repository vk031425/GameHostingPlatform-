
CREATE TABLE purchases (
                           id UUID PRIMARY KEY,

                           user_id UUID NOT NULL,
                           game_id UUID NOT NULL,
                           developer_id UUID NOT NULL,

                           order_id VARCHAR(255),
                           payment_id VARCHAR(255),

                           amount NUMERIC(12, 2) NOT NULL,
                           currency VARCHAR(10) NOT NULL DEFAULT 'INR',

                           platform_fee NUMERIC(12, 2),
                           developer_earning NUMERIC(12, 2),

                           payment_provider VARCHAR(50) NOT NULL DEFAULT 'razorpay',
                           status VARCHAR(20) NOT NULL DEFAULT 'created',

                           refunded_at TIMESTAMP,

                           created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                           updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                           CONSTRAINT fk_purchases_user
                               FOREIGN KEY (user_id) REFERENCES users(id),

                           CONSTRAINT fk_purchases_game
                               FOREIGN KEY (game_id) REFERENCES games(id),

                           CONSTRAINT fk_purchases_developer
                               FOREIGN KEY (developer_id) REFERENCES users(id),

                           CONSTRAINT uq_purchase_user_game
                               UNIQUE (user_id, game_id),

                           CONSTRAINT chk_purchase_amount
                               CHECK (amount >= 0),

                           CONSTRAINT chk_purchase_platform_fee
                               CHECK (platform_fee IS NULL OR platform_fee >= 0),

                           CONSTRAINT chk_purchase_developer_earning
                               CHECK (developer_earning IS NULL OR developer_earning >= 0),

                           CONSTRAINT chk_purchase_status
                               CHECK (status IN ('created', 'success', 'failed', 'refunded'))
);

CREATE INDEX idx_purchases_game_id
    ON purchases(game_id);

CREATE INDEX idx_purchases_developer_id
    ON purchases(developer_id);

CREATE INDEX idx_purchases_status
    ON purchases(status);

CREATE INDEX idx_purchases_order_id
    ON purchases(order_id);

CREATE INDEX idx_purchases_payment_id
    ON purchases(payment_id);
