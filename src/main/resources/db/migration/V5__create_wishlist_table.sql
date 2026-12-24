-- Saved listings (ERD v3)

CREATE TABLE wishlists (
    -- User id from auth-service, no FK because it is another database
    user_id     BIGINT       NOT NULL,
    listing_id  BIGINT       NOT NULL REFERENCES listings (id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    PRIMARY KEY (user_id, listing_id)
);

CREATE INDEX idx_wishlists_listing_id ON wishlists (listing_id);
