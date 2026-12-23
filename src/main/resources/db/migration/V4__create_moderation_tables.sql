-- System checks on a listing and what the admins decided (ERD v3)

-- One row per failed check. detail is JSON text with the numbers for the admin web
CREATE TABLE listing_flags (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    listing_id  BIGINT        NOT NULL REFERENCES listings (id) ON DELETE CASCADE,
    flag_type   VARCHAR(20)   NOT NULL,
    detail      VARCHAR(255),
    resolved    BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_listing_flags_flag_type CHECK (flag_type IN ('DUPLICATE_PHOTOS', 'PRICE_TOO_HIGH', 'BANNED_PHONE'))
);

-- Rows are only added, never changed. The owner sees the reason
CREATE TABLE moderation_logs (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    listing_id  BIGINT        NOT NULL REFERENCES listings (id) ON DELETE CASCADE,
    -- User id from auth-service, no FK because it is another database
    admin_id    BIGINT        NOT NULL,
    action      VARCHAR(20)   NOT NULL,
    reason      TEXT,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_moderation_logs_action CHECK (action IN ('APPROVE', 'REQUEST_CHANGES', 'REJECT', 'PAUSE'))
);

CREATE INDEX idx_listing_flags_listing_id_resolved ON listing_flags (listing_id, resolved);
CREATE INDEX idx_moderation_logs_listing_id ON moderation_logs (listing_id);
