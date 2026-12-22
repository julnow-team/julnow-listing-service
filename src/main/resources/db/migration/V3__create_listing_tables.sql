-- Listings, their photos and the extra details per type (ERD v3)

CREATE TABLE listings (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- User id from auth-service, no FK because it is another database
    owner_id          BIGINT         NOT NULL,
    subcategory_id    SMALLINT       NOT NULL REFERENCES subcategories (id) ON DELETE RESTRICT,
    title             VARCHAR(150)   NOT NULL,
    description       TEXT           NOT NULL,
    price             NUMERIC(12,2)  NOT NULL,
    price_unit        VARCHAR(10)    NOT NULL,
    discount_type     VARCHAR(10)    NOT NULL DEFAULT 'NONE',
    discount_value    NUMERIC(12,2)  NOT NULL DEFAULT 0,
    fee_type          VARCHAR(10)    NOT NULL DEFAULT 'NONE',
    fee_value         NUMERIC(12,2)  NOT NULL DEFAULT 0,
    max_guests        SMALLINT,
    province          VARCHAR(50)    NOT NULL,
    area              VARCHAR(100),
    address           VARCHAR(255),
    latitude          NUMERIC(9,6),
    longitude         NUMERIC(9,6),
    contact_name      VARCHAR(100),
    contact_phone     VARCHAR(60),
    contact_email     VARCHAR(150),
    contact_telegram  VARCHAR(150),
    status            VARCHAR(20)    NOT NULL DEFAULT 'PENDING_REVIEW',
    availability      VARCHAR(10)    NOT NULL DEFAULT 'AVAILABLE',
    is_featured       BOOLEAN        NOT NULL DEFAULT FALSE,
    view_count        INT            NOT NULL DEFAULT 0,
    rating_avg        NUMERIC(2,1)   NOT NULL DEFAULT 0,
    rating_count      INT            NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ    NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_listings_price CHECK (price >= 0),
    CONSTRAINT chk_listings_price_unit CHECK (price_unit IN ('HOUR', 'DAY', 'NIGHT', 'MONTH')),
    CONSTRAINT chk_listings_discount_type CHECK (discount_type IN ('NONE', 'PERCENT', 'AMOUNT')),
    CONSTRAINT chk_listings_discount_value CHECK (discount_value >= 0),
    CONSTRAINT chk_listings_discount_percent CHECK (discount_type <> 'PERCENT' OR discount_value <= 100),
    CONSTRAINT chk_listings_fee_type CHECK (fee_type IN ('NONE', 'PERCENT', 'AMOUNT')),
    CONSTRAINT chk_listings_fee_value CHECK (fee_value >= 0),
    CONSTRAINT chk_listings_fee_percent CHECK (fee_type <> 'PERCENT' OR fee_value <= 100),
    CONSTRAINT chk_listings_max_guests CHECK (max_guests > 0),
    CONSTRAINT chk_listings_status CHECK (status IN ('PENDING_REVIEW', 'ACTIVE', 'CHANGES_REQUESTED', 'REJECTED', 'PAUSED')),
    CONSTRAINT chk_listings_availability CHECK (availability IN ('AVAILABLE', 'OCCUPIED')),
    CONSTRAINT chk_listings_view_count CHECK (view_count >= 0),
    CONSTRAINT chk_listings_rating_avg CHECK (rating_avg BETWEEN 0 AND 5),
    CONSTRAINT chk_listings_rating_count CHECK (rating_count >= 0)
);

-- Only for RENTAL and STAY listings
CREATE TABLE property_details (
    listing_id          BIGINT PRIMARY KEY REFERENCES listings (id) ON DELETE CASCADE,
    bedrooms            SMALLINT,
    bathrooms           SMALLINT,
    size_m2             NUMERIC(8,2),
    floor               VARCHAR(20),
    facing              VARCHAR(20),
    furnished           VARCHAR(10),
    building_age_years  SMALLINT,
    pet_friendly        BOOLEAN,
    bed_type            VARCHAR(50),

    CONSTRAINT chk_property_details_bedrooms CHECK (bedrooms >= 0),
    CONSTRAINT chk_property_details_bathrooms CHECK (bathrooms >= 0),
    CONSTRAINT chk_property_details_size_m2 CHECK (size_m2 > 0),
    CONSTRAINT chk_property_details_furnished CHECK (furnished IN ('FULL', 'PARTLY', 'NONE'))
);

-- Only for TRAVEL listings
CREATE TABLE vehicle_details (
    listing_id  BIGINT PRIMARY KEY REFERENCES listings (id) ON DELETE CASCADE,
    make        VARCHAR(50),
    model       VARCHAR(50),
    year        SMALLINT,
    spec        VARCHAR(255)
);

-- Up to 10 photos, sort_order 0 is the cover. content_hash finds duplicate photos
CREATE TABLE listing_photos (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    listing_id    BIGINT        NOT NULL REFERENCES listings (id) ON DELETE CASCADE,
    url           VARCHAR(500)  NOT NULL,
    content_hash  VARCHAR(64),
    sort_order    SMALLINT      NOT NULL,

    CONSTRAINT chk_listing_photos_sort_order CHECK (sort_order BETWEEN 0 AND 9),
    CONSTRAINT uq_listing_photos_listing_id_sort_order UNIQUE (listing_id, sort_order)
);

CREATE INDEX idx_listings_status_created_at ON listings (status, created_at DESC, id DESC);
CREATE INDEX idx_listings_status_subcategory_id ON listings (status, subcategory_id);
CREATE INDEX idx_listings_status_price ON listings (status, price);
CREATE INDEX idx_listings_province_area ON listings (province, area);
CREATE INDEX idx_listings_owner_id ON listings (owner_id);
CREATE INDEX idx_listing_photos_content_hash ON listing_photos (content_hash);
