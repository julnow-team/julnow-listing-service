-- Five live listings of the second demo owner (1002, on TRIAL), so the next approve shows the listing limit.
-- Only for the dev profile (config/ListingSeeder). Each one is added only when its title is not there yet,
-- with its details and photos, so this file is safe to run again.

WITH demo (subcategory, title, description, price, max_guests, province, area, photos) AS (
    VALUES
    ('ROOM', 'Room with balcony near Russian Market', 'Bright room on a quiet street. Wifi and water included.',
     180.00, 2, 'Phnom Penh', 'Toul Tom Poung', 'vuthy-room'),
    ('APARTMENT', 'អាផាតមិន 2 បន្ទប់គេង នៅទួលគោក', 'ជិតផ្សារ និងសាលារៀន មានកន្លែងចតម៉ូតូ។',
     420.00, 4, 'Phnom Penh', 'Toul Kork', 'vuthy-apartment'),
    ('HOTEL', 'Family guesthouse in Kampot', 'Double room by the river, bicycles for guests.',
     22.00, 3, 'Kampot', 'Kampong Bay', 'vuthy-guesthouse'),
    ('MOTO', 'ម៉ូតូ Honda Dream ជួលប្រចាំថ្ងៃ', 'ម៉ូតូស្អាត សន្សំសាំង មានមួកសុវត្ថិភាពពីរ។',
     8.00, NULL, 'Siem Reap', 'Sala Kamreuk', 'vuthy-moto'),
    ('CAR', 'Toyota Highlander with driver', 'Seven seats for trips to the province. Fuel not included.',
     70.00, 6, 'Phnom Penh', 'Sen Sok', 'vuthy-car')
), added AS (
    INSERT INTO listings (owner_id, subcategory_id, title, description, price, price_unit, max_guests, province, area,
                          contact_name, contact_phone, status)
    SELECT 1002, s.id, d.title, d.description, d.price, s.default_price_unit, d.max_guests, d.province, d.area,
           'Chan Vuthy', '098 222 333', 'ACTIVE'
    FROM demo d
    JOIN subcategories s ON s.code = d.subcategory
    WHERE NOT EXISTS (SELECT 1 FROM listings l WHERE l.title = d.title)
    RETURNING id, title
), added_property AS (
    INSERT INTO property_details (listing_id, bedrooms, bathrooms, size_m2, furnished)
    SELECT added.id, v.bedrooms, v.bathrooms, v.size_m2, 'FULL'
    FROM added
    JOIN (VALUES
        ('Room with balcony near Russian Market', 1, 1, 24.00),
        ('អាផាតមិន 2 បន្ទប់គេង នៅទួលគោក', 2, 1, 70.00),
        ('Family guesthouse in Kampot', 1, 1, 26.00)
    ) AS v (title, bedrooms, bathrooms, size_m2) ON v.title = added.title
), added_vehicle AS (
    INSERT INTO vehicle_details (listing_id, make, model, year, spec)
    SELECT added.id, v.make, v.model, v.year, v.spec
    FROM added
    JOIN (VALUES
        ('ម៉ូតូ Honda Dream ជួលប្រចាំថ្ងៃ', 'Honda', 'Dream', 2021, '125cc'),
        ('Toyota Highlander with driver', 'Toyota', 'Highlander', 2015, '3.5L, automatic')
    ) AS v (title, make, model, year, spec) ON v.title = added.title
)
INSERT INTO listing_photos (listing_id, url, sort_order)
SELECT added.id, 'https://picsum.photos/seed/julnow-' || demo.photos || '-' || n || '/800/600', n
FROM added
JOIN demo ON demo.title = added.title
CROSS JOIN generate_series(0, 2) AS n;
