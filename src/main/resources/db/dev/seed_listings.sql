-- Demo listings, only for the dev profile (config/ListingSeeder). Not a Flyway migration.
-- owner_id 1001 and 1002 are the demo owners in auth-service (DemoUserSeeder).

INSERT INTO listings (owner_id, subcategory_id, title, description, price, price_unit, discount_type, discount_value,
                      fee_type, fee_value, max_guests, province, area, address, latitude, longitude, status,
                      pause_reason, created_at)
SELECT 1001, s.id, v.title, v.description, v.price, s.default_price_unit, v.discount_type, v.discount_value,
       v.fee_type, v.fee_value, v.max_guests, v.province, v.area, v.address, v.latitude, v.longitude, v.status,
       CASE WHEN v.status = 'PAUSED' THEN 'ADMIN' END,
       NOW() - make_interval(hours => v.hours_ago)
FROM (VALUES
    ('ROOM', 'Studio room near AEON Mall', 'Quiet room with a balcony, 5 minutes to AEON Mall. Water and Wifi included.',
     250.00, 'NONE', 0, 'NONE', 0, 2, 'Phnom Penh', 'Tonle Bassac', 'Street 3', 11.548300, 104.933500, 'ACTIVE', 1),
    ('CONDO', 'ខុនដូ 1 បន្ទប់គេង នៅ BKK1', 'ខុនដូជាន់ខ្ពស់ មានអាងហែលទឹក និងកន្លែងហាត់ប្រាណ។',
     650.00, 'PERCENT', 10, 'AMOUNT', 20, 2, 'Phnom Penh', 'BKK1', 'Street 308', 11.550600, 104.925400, 'ACTIVE', 5),
    ('APARTMENT', 'Family apartment in Toul Kork', 'Two bedrooms, a big kitchen and parking for one car.',
     480.00, 'NONE', 0, 'NONE', 0, 4, 'Phnom Penh', 'Toul Kork', 'Street 315', 11.578900, 104.897700, 'ACTIVE', 12),
    ('HOTEL', 'Riverside hotel in Siem Reap', 'Double room close to Pub Street and the Old Market. Breakfast included.',
     35.00, 'NONE', 0, 'PERCENT', 10, 2, 'Siem Reap', 'Old Market', 'Pokambor Avenue', 13.354100, 103.855300, 'ACTIVE', 24),
    ('RESORT', 'Beach resort bungalow', 'Wooden bungalow with a sea view, 2 minutes to the beach.',
     80.00, 'AMOUNT', 15, 'PERCENT', 10, 3, 'Preah Sihanouk', 'Otres', NULL, 10.571800, 103.555200, 'ACTIVE', 36),
    ('VILLA', 'វីឡាមានអាងហែលទឹក នៅកំពត', 'វីឡា 4 បន្ទប់គេង សម្រាប់គ្រួសារ ឬក្រុមមិត្តភក្តិ។',
     180.00, 'NONE', 0, 'AMOUNT', 25, 10, 'Kampot', 'Teuk Chhou', NULL, 10.632500, 104.153300, 'ACTIVE', 48),
    ('MOTO', 'Honda PCX for daily rent', 'Automatic, two helmets included. Full tank at pick up.',
     12.00, 'NONE', 0, 'NONE', 0, NULL, 'Siem Reap', 'Wat Bo', NULL, 13.357200, 103.861900, 'ACTIVE', 60),
    ('CAR', 'Toyota Prius with air con', 'Clean car for city trips. Self drive, driving license needed.',
     40.00, 'PERCENT', 5, 'NONE', 0, 4, 'Phnom Penh', 'Daun Penh', NULL, 11.568900, 104.926300, 'ACTIVE', 72),
    ('BIKE', 'Mountain bike for Angkor', 'Good brakes and a lock. Free map of the temples.',
     5.00, 'NONE', 0, 'NONE', 0, 1, 'Siem Reap', 'Svay Dangkum', NULL, 13.362800, 103.848100, 'ACTIVE', 96),
    -- Guests must not see these two
    ('ROOM', 'Room waiting for review', 'An admin has to check this listing first.',
     150.00, 'NONE', 0, 'NONE', 0, 1, 'Phnom Penh', 'Sen Sok', NULL, NULL, NULL, 'PENDING_REVIEW', 2),
    ('HOTEL', 'Paused hotel', 'This listing was paused.',
     28.00, 'NONE', 0, 'NONE', 0, 2, 'Battambang', NULL, NULL, NULL, NULL, 'PAUSED', 120)
) AS v (subcategory, title, description, price, discount_type, discount_value, fee_type, fee_value, max_guests,
        province, area, address, latitude, longitude, status, hours_ago)
JOIN subcategories s ON s.code = v.subcategory
ORDER BY v.hours_ago DESC;

INSERT INTO property_details (listing_id, bedrooms, bathrooms, size_m2, floor, furnished, pet_friendly, bed_type)
SELECT l.id, v.bedrooms, v.bathrooms, v.size_m2, v.floor, v.furnished, v.pet_friendly, v.bed_type
FROM (VALUES
    ('ROOM',      1, 1, 28.00,  '3rd',  'FULL',   FALSE, '1 Queen Bed'),
    ('CONDO',     1, 1, 45.00,  '18th', 'FULL',   FALSE, '1 King Bed'),
    ('APARTMENT', 2, 2, 85.00,  '2nd',  'PARTLY', TRUE,  '2 Queen Beds'),
    ('HOTEL',     1, 1, 24.00,  '1st',  'FULL',   FALSE, '1 Double Bed'),
    ('RESORT',    1, 1, 30.00,  NULL,   'FULL',   FALSE, '1 King Bed'),
    ('VILLA',     4, 3, 220.00, NULL,   'FULL',   TRUE,  '4 Queen Beds')
) AS v (subcategory, bedrooms, bathrooms, size_m2, floor, furnished, pet_friendly, bed_type)
JOIN subcategories s ON s.code = v.subcategory
JOIN listings l ON l.subcategory_id = s.id AND l.status = 'ACTIVE';

INSERT INTO vehicle_details (listing_id, make, model, year, spec)
SELECT l.id, v.make, v.model, v.year, v.spec
FROM (VALUES
    ('MOTO', 'Honda',  'PCX',    2022, '150cc, automatic'),
    ('CAR',  'Toyota', 'Prius',  2012, '1.8L hybrid, automatic'),
    ('BIKE', 'Giant',  'Talon',  2021, '27.5 inch, 18 gears')
) AS v (subcategory, make, model, year, spec)
JOIN subcategories s ON s.code = v.subcategory
JOIN listings l ON l.subcategory_id = s.id AND l.status = 'ACTIVE';

-- Three photos for each active listing
INSERT INTO listing_photos (listing_id, url, sort_order)
SELECT l.id, 'https://picsum.photos/seed/julnow-' || LOWER(s.code) || '-' || n || '/800/600', n
FROM listings l
JOIN subcategories s ON s.id = l.subcategory_id
CROSS JOIN generate_series(0, 2) AS n
WHERE l.status = 'ACTIVE';
