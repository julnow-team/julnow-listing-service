package com.julnow.listing.mapper.listing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

import com.julnow.listing.TestListings;
import com.julnow.listing.model.PriceUnit;
import com.julnow.listing.model.listing.AdminListingDetail;
import com.julnow.listing.model.listing.AdminListingPhoto;
import com.julnow.listing.model.listing.AdminListingSummary;
import com.julnow.listing.model.listing.ListingStats;
import com.julnow.listing.model.listing.ListingStatus;

// Runs against the local Postgres, every test is rolled back.
// The database has other listings too, so the titles here start with "T31x" and the tests search for it
@MybatisTest
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AdminListingMapperTest {

    private static final String MINE = "T31x";

    @Autowired
    private AdminListingMapper adminListingMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void everyStatusIsInTheListAndTheFilterPicksOne() {
        for (ListingStatus status : ListingStatus.values()) {
            insert("ROOM", status.name(), status, 1);
        }

        assertEquals(5, find(null, null, null, MINE).size());
        for (ListingStatus status : ListingStatus.values()) {
            assertEquals(List.of(MINE + " " + status), titles(find(status, null, null, MINE)));
            assertEquals(1, adminListingMapper.countAll(status, null, null, MINE, null));
        }
    }

    @Test
    void filterByCategory() {
        insert("ROOM", "Room", ListingStatus.ACTIVE, 1);
        insert("CAR", "Car", ListingStatus.ACTIVE, 2);

        assertEquals(List.of("T31x Car"), titles(find(null, "TRAVEL", null, MINE)));
        assertEquals(List.of(), titles(find(null, "UNKNOWN", null, MINE)));
        assertEquals(1, adminListingMapper.countAll(null, "TRAVEL", null, MINE, null));
    }

    @Test
    void filterByFlagged() {
        long flagged = insert("ROOM", "Flagged", ListingStatus.PENDING_REVIEW, 1);
        TestListings.addFlag(jdbcTemplate, flagged, "BANNED_PHONE", null, false);
        TestListings.addFlag(jdbcTemplate, flagged, "PRICE_TOO_HIGH", null, false);
        long resolved = insert("ROOM", "Resolved", ListingStatus.ACTIVE, 2);
        TestListings.addFlag(jdbcTemplate, resolved, "BANNED_PHONE", null, true);
        insert("ROOM", "Clean", ListingStatus.ACTIVE, 3);

        assertEquals(List.of("T31x Flagged"), titles(find(null, null, true, MINE)));
        assertEquals(List.of("T31x Resolved", "T31x Clean"), titles(find(null, null, false, MINE)));
        assertEquals(1, adminListingMapper.countAll(null, null, true, MINE, null));
        assertEquals(2, adminListingMapper.countAll(null, null, false, MINE, null));
    }

    @Test
    void keywordIsInTheTitleOrTheListingId() {
        long id = insert("ROOM", "Room", ListingStatus.ACTIVE, 1);
        insert("ROOM", "JN-" + id, ListingStatus.ACTIVE, 2);

        assertEquals(List.of("T31x Room", "T31x JN-" + id),
                titles(adminListingMapper.findAll(null, null, null, "JN-" + id, id, false, 10, 0)));
        assertEquals(2, adminListingMapper.countAll(null, null, null, "JN-" + id, id));
    }

    @Test
    void listingIdStillFollowsTheOtherFilters() {
        long id = insert("ROOM", "Room", ListingStatus.ACTIVE, 1);

        assertEquals(0, adminListingMapper.countAll(ListingStatus.PAUSED, null, null, "JN-" + id, id));
    }

    @Test
    void escapedKeywordIsPlainText() {
        insert("ROOM", "sale 50% off", ListingStatus.ACTIVE, 1);
        insert("ROOM", "sale 501", ListingStatus.ACTIVE, 2);

        assertEquals(List.of("T31x sale 50% off"), titles(find(null, null, null, "t31x sale 50\\%")));
    }

    @Test
    void sortByUpdatedAtAndThenId() {
        insert("ROOM", "Old", ListingStatus.ACTIVE, 5);
        insert("ROOM", "First", ListingStatus.ACTIVE, 1);
        insert("ROOM", "Second", ListingStatus.ACTIVE, 1);

        assertEquals(List.of("T31x Second", "T31x First", "T31x Old"), titles(find(null, null, null, MINE)));
        assertEquals(List.of("T31x Old", "T31x First", "T31x Second"),
                titles(adminListingMapper.findAll(null, null, null, MINE, null, true, 10, 0)));
        assertEquals(List.of("T31x First"),
                titles(adminListingMapper.findAll(null, null, null, MINE, null, false, 1, 1)));
    }

    @Test
    void allFieldsOfARow() {
        long id = insert("ROOM", "Room", ListingStatus.PAUSED, 1);

        AdminListingSummary listing = find(null, null, null, MINE).get(0);

        assertEquals(id, listing.getId());
        assertEquals("RENTAL", listing.getCategory());
        assertEquals("ROOM", listing.getSubcategory());
        assertEquals(new BigDecimal("250.00"), listing.getPrice());
        assertEquals(PriceUnit.MONTH, listing.getPriceUnit());
        assertEquals("Phnom Penh", listing.getProvince());
        assertEquals(ListingStatus.PAUSED, listing.getStatus());
        assertNotNull(listing.getCreatedAt());
        assertNotNull(listing.getUpdatedAt());
    }

    @Test
    void detailOfAnyStatusWithContactAndProperty() {
        long id = insert("ROOM", "Room", ListingStatus.REJECTED, 1);
        jdbcTemplate.update("INSERT INTO property_details (listing_id, bedrooms, size_m2) VALUES (?, 2, 28.5)", id);
        jdbcTemplate.update("UPDATE listings SET contact_name = 'Sok Dara', max_guests = 3 WHERE id = ?", id);

        AdminListingDetail listing = adminListingMapper.findById(id).orElseThrow();

        assertEquals(ListingStatus.REJECTED, listing.getStatus());
        assertEquals("Sok Dara", listing.getContactName());
        assertEquals("012345678", listing.getContactPhone());
        assertEquals("BKK1", listing.getArea());
        assertEquals(3, listing.getMaxGuests());
        assertEquals(2, listing.getProperty().getBedrooms());
        assertEquals(new BigDecimal("28.50"), listing.getProperty().getSizeM2());
        assertNull(listing.getVehicle());
        assertTrue(listing.getPhotos().isEmpty());
        assertTrue(adminListingMapper.findById(0L).isEmpty());
    }

    @Test
    void duplicateOnlyWhenAnotherListingHasTheSamePhoto() {
        long id = insert("ROOM", "Room", ListingStatus.PENDING_REVIEW, 1);
        long other = insert("ROOM", "Other", ListingStatus.ACTIVE, 1);
        TestListings.addPhotoWithHash(jdbcTemplate, id, "t31-own", 2);
        TestListings.addPhotoWithHash(jdbcTemplate, id, "t31-own", 1);
        TestListings.addPhotoWithHash(jdbcTemplate, id, "t31-shared", 0);
        TestListings.addPhoto(jdbcTemplate, id, "https://img.test/no-hash.jpg", 3);
        TestListings.addPhotoWithHash(jdbcTemplate, other, "t31-shared", 0);
        TestListings.addPhoto(jdbcTemplate, other, "https://img.test/no-hash.jpg", 1);

        List<AdminListingPhoto> photos = adminListingMapper.findById(id).orElseThrow().getPhotos();

        assertEquals(List.of(0, 1, 2, 3), photos.stream().map(AdminListingPhoto::getSortOrder).toList());
        assertEquals(List.of(true, false, false, false), photos.stream().map(AdminListingPhoto::isDuplicate).toList());
        assertNotNull(photos.get(0).getId());
    }

    @Test
    void updateStatusAlsoSetsUpdatedAt() {
        long id = insert("ROOM", "Room", ListingStatus.PENDING_REVIEW, 5);
        long other = insert("ROOM", "Other", ListingStatus.PENDING_REVIEW, 5);

        adminListingMapper.updateStatus(id, ListingStatus.ACTIVE);

        assertEquals(ListingStatus.ACTIVE, adminListingMapper.lockStatus(id).orElseThrow());
        assertEquals(ListingStatus.PENDING_REVIEW, adminListingMapper.lockStatus(other).orElseThrow());
        assertTrue(adminListingMapper.lockStatus(0L).isEmpty());
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM listings WHERE title LIKE 'T31x%' AND updated_at = NOW()", Integer.class));
    }

    @Test
    void stats() {
        // Other listings are there too, so every number is compared with a count from before
        long pending = count("status = 'PENDING_REVIEW'");
        long paused = count("status = 'PAUSED'");
        long active = count("status = 'ACTIVE'");
        long flaggedPending = count("status = 'PENDING_REVIEW' AND id IN (SELECT listing_id FROM listing_flags WHERE NOT resolved)");
        long flagged = insert("ROOM", "Two flags", ListingStatus.PENDING_REVIEW, 1);
        TestListings.addFlag(jdbcTemplate, flagged, "BANNED_PHONE", null, false);
        TestListings.addFlag(jdbcTemplate, flagged, "PRICE_TOO_HIGH", null, false);
        long resolved = insert("ROOM", "Resolved", ListingStatus.PENDING_REVIEW, 1);
        TestListings.addFlag(jdbcTemplate, resolved, "BANNED_PHONE", null, true);
        long pausedWithFlag = insert("ROOM", "Paused", ListingStatus.PAUSED, 1);
        TestListings.addFlag(jdbcTemplate, pausedWithFlag, "BANNED_PHONE", null, false);

        ListingStats stats = adminListingMapper.countStats();

        assertEquals(pending + 2, stats.getPendingReview());
        assertEquals(paused + 1, stats.getPaused());
        assertEquals(active, stats.getActive());
        assertEquals(count("status = 'CHANGES_REQUESTED'"), stats.getChangesRequested());
        assertEquals(count("status = 'REJECTED'"), stats.getRejected());
        assertEquals(flaggedPending + 1, stats.getFlaggedPending());
    }

    // daysAgo sets updated_at
    private long insert(String subcategory, String title, ListingStatus status, int daysAgo) {
        long id = TestListings.insert(jdbcTemplate, subcategory, MINE + " " + title, status.name(), daysAgo);
        jdbcTemplate.update("UPDATE listings SET updated_at = created_at WHERE id = ?", id);
        return id;
    }

    private long count(String where) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM listings WHERE " + where, Long.class);
    }

    private List<AdminListingSummary> find(ListingStatus status, String category, Boolean flagged, String keyword) {
        return adminListingMapper.findAll(status, category, flagged, keyword, null, false, 10, 0);
    }

    private static List<String> titles(List<AdminListingSummary> listings) {
        return listings.stream().map(AdminListingSummary::getTitle).toList();
    }
}
