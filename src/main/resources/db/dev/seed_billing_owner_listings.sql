-- Two live listings of the demo owner 993 (DemoUserSeeder in auth-service). The billing job pauses them,
-- and they come back when the owner pays. Only for the dev profile (config/ListingSeeder).
-- Each one is added only when its title is not there yet, so this file is safe to run again.

WITH demo (subcategory, title, description, price, max_guests, province, area, photos) AS (
    VALUES
    ('ROOM', 'Room near the Royal Palace', 'Room with air con, 5 minutes walk to the riverside.',
     210.00, 2, 'Phnom Penh', 'Daun Penh', 'sokun-room'),
    ('HOTEL', 'Guesthouse near Kep crab market', 'Double room with a garden, close to the sea.',
     25.00, 2, 'Kep', 'Kep', 'sokun-guesthouse')
), added AS (
    INSERT INTO listings (owner_id, subcategory_id, title, description, price, price_unit, max_guests, province, area,
                          contact_name, contact_phone, status)
    SELECT 993, s.id, d.title, d.description, d.price, s.default_price_unit, d.max_guests, d.province, d.area,
           'Chea Sokun', '097 222 333', 'ACTIVE'
    FROM demo d
    JOIN subcategories s ON s.code = d.subcategory
    WHERE NOT EXISTS (SELECT 1 FROM listings l WHERE l.title = d.title)
    RETURNING id, title
), added_property AS (
    INSERT INTO property_details (listing_id, bedrooms, bathrooms, furnished)
    SELECT id, 1, 1, 'FULL'
    FROM added
)
INSERT INTO listing_photos (listing_id, url, sort_order)
SELECT added.id, 'https://picsum.photos/seed/julnow-' || demo.photos || '-' || n || '/800/600', n
FROM added
JOIN demo ON demo.title = added.title
CROSS JOIN generate_series(0, 2) AS n;
