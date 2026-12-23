-- Two demo listings with flags for the admin review, only for the dev profile (config/ListingSeeder).
-- Each one is added only when its title is not there yet. Its details, photos and flags go in
-- only together with the new listing, so this file is safe to run again.

WITH added AS (
    INSERT INTO listings (owner_id, subcategory_id, title, description, price, price_unit, max_guests, province, area,
                          address, contact_name, contact_phone, status)
    SELECT 1001, s.id, 'Condo near Olympic Stadium', 'One bedroom on a high floor, close to the market and the stadium.',
           890.00, s.default_price_unit, 2, 'Phnom Penh', 'Olympic', 'Street 274', 'Sok Dara', '012 345 678', 'PENDING_REVIEW'
    FROM subcategories s
    WHERE s.code = 'CONDO'
      AND NOT EXISTS (SELECT 1 FROM listings WHERE title = 'Condo near Olympic Stadium')
    RETURNING id
), added_details AS (
    INSERT INTO property_details (listing_id, bedrooms, bathrooms, size_m2, floor, furnished, pet_friendly, bed_type)
    SELECT id, 1, 1, 48.00, '15th', 'FULL', FALSE, '1 King Bed'
    FROM added
), added_photos AS (
    INSERT INTO listing_photos (listing_id, url, content_hash, sort_order)
    SELECT added.id, 'https://picsum.photos/seed/julnow-olympic-' || n || '/800/600', 'demo-olympic-' || n, n
    FROM added
    CROSS JOIN generate_series(0, 2) AS n
)
INSERT INTO listing_flags (listing_id, flag_type, detail)
SELECT id, 'PRICE_TOO_HIGH', '{"percentAboveAverage": 41, "areaAveragePrice": 630}'
FROM added;

-- Uses the first two photos of the condo above
WITH added AS (
    INSERT INTO listings (owner_id, subcategory_id, title, description, price, price_unit, max_guests, province, area,
                          contact_name, contact_phone, status)
    SELECT 1002, s.id, 'Cheap condo, call me now', 'Very good price. Pay the deposit today to keep the room.',
           120.00, s.default_price_unit, 2, 'Phnom Penh', 'Olympic', 'Chan Vuthy', '098 765 432', 'PENDING_REVIEW'
    FROM subcategories s
    WHERE s.code = 'CONDO'
      AND NOT EXISTS (SELECT 1 FROM listings WHERE title = 'Cheap condo, call me now')
    RETURNING id
), added_details AS (
    INSERT INTO property_details (listing_id, bedrooms, bathrooms)
    SELECT id, 1, 1
    FROM added
), added_photos AS (
    INSERT INTO listing_photos (listing_id, url, content_hash, sort_order)
    SELECT added.id, 'https://picsum.photos/seed/julnow-olympic-' || n || '/800/600', 'demo-olympic-' || n, n
    FROM added
    CROSS JOIN generate_series(0, 1) AS n
)
INSERT INTO listing_flags (listing_id, flag_type, detail)
SELECT added.id, v.flag_type, v.detail
FROM added
CROSS JOIN (VALUES
    ('DUPLICATE_PHOTOS', (SELECT json_build_object('matchedListingId', MIN(id), 'matchedPhotos', 2)::text
                          FROM listings
                          WHERE title = 'Condo near Olympic Stadium')),
    ('BANNED_PHONE', NULL)
) AS v (flag_type, detail);
