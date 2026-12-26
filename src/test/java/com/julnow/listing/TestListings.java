package com.julnow.listing;

import org.springframework.jdbc.core.JdbcTemplate;

// Adds listings for a test. Use it inside a test that is rolled back
public final class TestListings {

    private TestListings() {
    }

    // daysAgo sets created_at, 0 is the newest. A PAUSED one was paused by an admin
    public static long insert(JdbcTemplate jdbcTemplate, String subcategory, String title, String status, int daysAgo) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO listings (owner_id, subcategory_id, title, description, price, price_unit,
                                      province, area, contact_phone, status, pause_reason, created_at)
                SELECT 7, id, ?, 'Test description', 250, default_price_unit,
                       'Phnom Penh', 'BKK1', '012345678', ?, CASE WHEN ? = 'PAUSED' THEN 'ADMIN' END,
                       NOW() - make_interval(days => ?)
                FROM subcategories WHERE code = ?
                RETURNING id""", Long.class, title, status, status, daysAgo, subcategory);
    }

    public static void addPhoto(JdbcTemplate jdbcTemplate, long listingId, String url, int sortOrder) {
        jdbcTemplate.update("INSERT INTO listing_photos (listing_id, url, sort_order) VALUES (?, ?, ?)",
                listingId, url, sortOrder);
    }

    public static void addPhotoWithHash(JdbcTemplate jdbcTemplate, long listingId, String hash, int sortOrder) {
        jdbcTemplate.update("INSERT INTO listing_photos (listing_id, url, content_hash, sort_order) VALUES (?, ?, ?, ?)",
                listingId, "https://img.test/" + hash + ".jpg", hash, sortOrder);
    }

    public static void addFlag(JdbcTemplate jdbcTemplate, long listingId, String type, String detail, boolean resolved) {
        jdbcTemplate.update("INSERT INTO listing_flags (listing_id, flag_type, detail, resolved) VALUES (?, ?, ?, ?)",
                listingId, type, detail, resolved);
    }

    // Closes the flags already in the local database, so a test sees only its own
    public static void resolveExistingFlags(JdbcTemplate jdbcTemplate) {
        jdbcTemplate.update("UPDATE listing_flags SET resolved = TRUE WHERE resolved = FALSE");
    }

    // Hides the listings already in the local database, so a test sees only its own
    public static void hideExisting(JdbcTemplate jdbcTemplate) {
        jdbcTemplate.update("UPDATE listings SET status = 'PAUSED', pause_reason = 'ADMIN' WHERE status = 'ACTIVE'");
    }
}
