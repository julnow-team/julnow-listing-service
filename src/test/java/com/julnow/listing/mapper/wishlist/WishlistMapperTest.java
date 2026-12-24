package com.julnow.listing.mapper.wishlist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

import com.julnow.listing.TestListings;
import com.julnow.listing.model.listing.ListingSummary;

// Against the local Postgres, every test is rolled back
@MybatisTest
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class WishlistMapperTest {

    private static final long USER = 990001;
    private static final long OTHER_USER = 990002;

    @Autowired
    private WishlistMapper wishlistMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void savedTwiceKeepsTheFirstDate() {
        long id = save("Room", 3);
        OffsetDateTime first = savedAt(id);

        wishlistMapper.insert(USER, id);

        assertEquals(first, savedAt(id));
        assertEquals(1, wishlistMapper.countAll(USER, null));
    }

    @Test
    void lastSavedFirst() {
        long old = save("Old", 5);
        long last = save("Last", 1);
        long middle = save("Middle", 3);

        assertEquals(List.of("Last", "Middle", "Old"), titles(wishlistMapper.findAll(USER, null, 10, 0)));
        assertEquals(List.of(last, middle, old), wishlistMapper.findListingIds(USER));
    }

    // Without the second sort a listing could be on two pages
    @Test
    void sameTimeIsOrderedByListingId() {
        long first = save("First", 1);
        long second = save("Second", 1);
        long third = save("Third", 1);

        assertEquals(List.of("Third", "Second"), titles(wishlistMapper.findAll(USER, null, 2, 0)));
        assertEquals(List.of("First"), titles(wishlistMapper.findAll(USER, null, 2, 2)));
        assertEquals(List.of(third, second, first), wishlistMapper.findListingIds(USER));
    }

    @Test
    void onlyAnActiveListingIsLocked() {
        for (String status : List.of("PENDING_REVIEW", "CHANGES_REQUESTED", "REJECTED", "PAUSED")) {
            long id = TestListings.insert(jdbcTemplate, "ROOM", "Room", status, 0);

            assertTrue(wishlistMapper.lockActive(id).isEmpty(), status);
        }
        long active = TestListings.insert(jdbcTemplate, "ROOM", "Room", "ACTIVE", 0);
        assertEquals(active, wishlistMapper.lockActive(active).orElseThrow());
    }

    @Test
    void deleteLeavesTheOtherUser() {
        long id = save("Room", 1);
        wishlistMapper.insert(OTHER_USER, id);

        wishlistMapper.delete(USER, id);

        assertEquals(List.of(), wishlistMapper.findListingIds(USER));
        assertEquals(List.of(id), wishlistMapper.findListingIds(OTHER_USER));
    }

    @Test
    void deletedListingTakesItsSaves() {
        long id = save("Room", 1);

        jdbcTemplate.update("DELETE FROM listings WHERE id = ?", id);

        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM wishlists WHERE listing_id = ?", Integer.class, id));
    }

    private long save(String title, int daysAgo) {
        long id = TestListings.insert(jdbcTemplate, "ROOM", title, "ACTIVE", 0);
        jdbcTemplate.update("""
                INSERT INTO wishlists (user_id, listing_id, created_at)
                VALUES (?, ?, NOW() - make_interval(days => ?))""", USER, id, daysAgo);
        return id;
    }

    private OffsetDateTime savedAt(long listingId) {
        return jdbcTemplate.queryForObject("SELECT created_at FROM wishlists WHERE user_id = ? AND listing_id = ?",
                OffsetDateTime.class, USER, listingId);
    }

    private static List<String> titles(List<ListingSummary> listings) {
        return listings.stream().map(ListingSummary::getTitle).toList();
    }
}
