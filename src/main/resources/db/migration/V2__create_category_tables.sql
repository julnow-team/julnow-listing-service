-- Master data: a stable code + one name row per locale. Logic and URLs use the code, never the name.
-- Every row should have an 'en' name (fallback). The DB does not check this, the seed below does it.

CREATE TABLE categories (
    id          SMALLINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code        VARCHAR(20)  NOT NULL UNIQUE,
    image_url   VARCHAR(500),
    sort_order  SMALLINT     NOT NULL DEFAULT 0,
    is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_categories_code CHECK (code ~ '^[A-Z][A-Z0-9_]*$')
);

CREATE TABLE category_translations (
    category_id  SMALLINT     NOT NULL REFERENCES categories (id) ON DELETE CASCADE,
    locale       VARCHAR(5)   NOT NULL,
    name         VARCHAR(50)  NOT NULL,

    PRIMARY KEY (category_id, locale),
    CONSTRAINT chk_category_translations_locale CHECK (locale IN ('en', 'km'))
);

CREATE TABLE subcategories (
    id                  SMALLINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    category_id         SMALLINT     NOT NULL REFERENCES categories (id) ON DELETE RESTRICT,
    code                VARCHAR(30)  NOT NULL UNIQUE,
    default_price_unit  VARCHAR(10)  NOT NULL,
    sort_order          SMALLINT     NOT NULL DEFAULT 0,
    is_active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_subcategories_code CHECK (code ~ '^[A-Z][A-Z0-9_]*$'),
    CONSTRAINT chk_subcategories_default_price_unit CHECK (default_price_unit IN ('HOUR', 'DAY', 'NIGHT', 'MONTH'))
);

CREATE TABLE subcategory_translations (
    subcategory_id  SMALLINT     NOT NULL REFERENCES subcategories (id) ON DELETE CASCADE,
    locale          VARCHAR(5)   NOT NULL,
    name            VARCHAR(50)  NOT NULL,

    PRIMARY KEY (subcategory_id, locale),
    CONSTRAINT chk_subcategory_translations_locale CHECK (locale IN ('en', 'km'))
);

CREATE INDEX idx_categories_sort_order ON categories (sort_order);
CREATE INDEX idx_subcategories_category_id_sort_order ON subcategories (category_id, sort_order);

-- Seed. Khmer names are a draft, the team checks them before merge
INSERT INTO categories (code, sort_order) VALUES
    ('RENTAL', 1),
    ('STAY',   2),
    ('TRAVEL', 3);

INSERT INTO category_translations (category_id, locale, name)
SELECT c.id, v.locale, v.name
FROM (VALUES
    ('RENTAL', 'en', 'Rental'),
    ('RENTAL', 'km', 'ជួល'),
    ('STAY',   'en', 'Stay'),
    ('STAY',   'km', 'ស្នាក់នៅ'),
    ('TRAVEL', 'en', 'Travel'),
    ('TRAVEL', 'km', 'ធ្វើដំណើរ')
) AS v (code, locale, name)
JOIN categories c ON c.code = v.code;

INSERT INTO subcategories (category_id, code, default_price_unit, sort_order)
SELECT c.id, v.code, v.default_price_unit, v.sort_order
FROM (VALUES
    ('RENTAL', 'ROOM',      'MONTH', 1),
    ('RENTAL', 'CONDO',     'MONTH', 2),
    ('RENTAL', 'APARTMENT', 'MONTH', 3),
    ('STAY',   'HOTEL',     'NIGHT', 1),
    ('STAY',   'RESORT',    'NIGHT', 2),
    ('STAY',   'VILLA',     'NIGHT', 3),
    ('TRAVEL', 'MOTO',      'DAY',   1),
    ('TRAVEL', 'CAR',       'DAY',   2),
    ('TRAVEL', 'BIKE',      'DAY',   3)
) AS v (category_code, code, default_price_unit, sort_order)
JOIN categories c ON c.code = v.category_code;

INSERT INTO subcategory_translations (subcategory_id, locale, name)
SELECT s.id, v.locale, v.name
FROM (VALUES
    ('ROOM',      'en', 'Room'),
    ('ROOM',      'km', 'បន្ទប់'),
    ('CONDO',     'en', 'Condo'),
    ('CONDO',     'km', 'ខុនដូ'),
    ('APARTMENT', 'en', 'Apartment'),
    ('APARTMENT', 'km', 'អាផាតមិន'),
    ('HOTEL',     'en', 'Hotel'),
    ('HOTEL',     'km', 'សណ្ឋាគារ'),
    ('RESORT',    'en', 'Resort'),
    ('RESORT',    'km', 'រីសត'),
    ('VILLA',     'en', 'Villa'),
    ('VILLA',     'km', 'វីឡា'),
    ('MOTO',      'en', 'Motorbike'),
    ('MOTO',      'km', 'ម៉ូតូ'),
    ('CAR',       'en', 'Car'),
    ('CAR',       'km', 'ឡាន'),
    ('BIKE',      'en', 'Bicycle'),
    ('BIKE',      'km', 'កង់')
) AS v (code, locale, name)
JOIN subcategories s ON s.code = v.code;
