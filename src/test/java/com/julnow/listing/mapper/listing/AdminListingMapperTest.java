package com.julnow.listing.mapper.listing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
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
import com.julnow.listing.model.listing.FlagCount;
import com.julnow.listing.model.listing.FlagType;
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

    @Autowired
    private SqlSessionTemplate sqlSession;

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

        adminListingMapper.updateStatus(id, ListingStatus.ACTIVE, null);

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

    @Test
    void submittedTodayStartsAtMidnightInCambodia() {
        // Not the time zone of the laptop, else a wrong midnight could pass
        jdbcTemplate.execute("SET LOCAL TIME ZONE 'UTC'");
        ListingStats before = adminListingMapper.countStats();
        Map<FlagType, Long> flagsBefore = submittedFlags();
        long today = insert("ROOM", "Midnight", ListingStatus.PENDING_REVIEW, 0);
        createdFromMidnight(today, "0 seconds");
        TestListings.addFlag(jdbcTemplate, today, "BANNED_PHONE", null, false);
        TestListings.addFlag(jdbcTemplate, today, "PRICE_TOO_HIGH", null, false);
        TestListings.addFlag(jdbcTemplate, today, "DUPLICATE_PHOTOS", null, true);
        long resolved = insert("ROOM", "Resolved", ListingStatus.ACTIVE, 0);
        TestListings.addFlag(jdbcTemplate, resolved, "BANNED_PHONE", null, true);
        long yesterday = insert("ROOM", "Yesterday", ListingStatus.PENDING_REVIEW, 0);
        createdFromMidnight(yesterday, "-1 second");
        TestListings.addFlag(jdbcTemplate, yesterday, "DUPLICATE_PHOTOS", null, false);

        // The rows were added without MyBatis, so it would answer from its cache
        sqlSession.clearCache();
        ListingStats stats = adminListingMapper.countStats();
        Map<FlagType, Long> flags = submittedFlags();

        assertEquals(before.getSubmitted() + 2, stats.getSubmitted());
        assertEquals(before.getFlaggedSubmitted() + 1, stats.getFlaggedSubmitted());
        assertEquals(flagsBefore.getOrDefault(FlagType.BANNED_PHONE, 0L) + 1, flags.get(FlagType.BANNED_PHONE));
        assertEquals(flagsBefore.getOrDefault(FlagType.PRICE_TOO_HIGH, 0L) + 1, flags.get(FlagType.PRICE_TOO_HIGH));
        assertEquals(flagsBefore.get(FlagType.DUPLICATE_PHOTOS), flags.get(FlagType.DUPLICATE_PHOTOS));
        // Every unresolved flag is a case, also of an older listing
        assertEquals(before.getCasesFromSystem() + 3, stats.getCasesFromSystem());
    }

    @Test
    void publishedFirstListingCountsAnOwnerOnce() {
        long before = adminListingMapper.countStats().getPublishedFirstListing();
        long first = insertOfOwner(990001, "New owner");
        long second = insertOfOwner(990001, "New owner again");
        log(first, "APPROVE", 2);
        log(second, "APPROVE", 1);
        long old = insertOfOwner(990002, "Old owner");
        long again = insertOfOwner(990002, "Old owner again");
        log(old, "APPROVE", 31);
        log(again, "APPROVE", 1);
        log(insertOfOwner(990003, "Rejected"), "REJECT", 1);

        sqlSession.clearCache();
        assertEquals(before + 1, adminListingMapper.countStats().getPublishedFirstListing());
    }

    @Test
    void riskExceptionsAreHighFirstThenNewest() {
        TestListings.resolveExistingFlags(jdbcTemplate);
        long twoFlags = insertFlagged("Two flags", 5, "PRICE_TOO_HIGH", "DUPLICATE_PHOTOS");
        long bannedPhone = insertFlagged("Banned phone", 3, "BANNED_PHONE");
        long medium = insertFlagged("Medium", 2, "PRICE_TOO_HIGH");
        // Same created_at as the one above, so the id decides
        long mediumLater = insertFlagged("Medium later", 2, "DUPLICATE_PHOTOS");
        insertFlagged("Fifth", 4, "PRICE_TOO_HIGH");
        long resolved = insert("ROOM", "Resolved", ListingStatus.ACTIVE, 0);
        TestListings.addFlag(jdbcTemplate, resolved, "BANNED_PHONE", null, true);

        List<AdminListingSummary> listings = adminListingMapper.findRiskExceptions(4);

        assertEquals(List.of(bannedPhone, twoFlags, mediumLater, medium),
                listings.stream().map(AdminListingSummary::getId).toList());
        assertEquals("T31x Banned phone", listings.get(0).getTitle());
        assertEquals("RENTAL", listings.get(0).getCategory());
        assertEquals("ROOM", listings.get(0).getSubcategory());
    }

    private long insertFlagged(String title, int daysAgo, String... flagTypes) {
        long id = insert("ROOM", title, ListingStatus.PENDING_REVIEW, daysAgo);
        for (String type : flagTypes) {
            TestListings.addFlag(jdbcTemplate, id, type, null, false);
        }
        return id;
    }

    private long insertOfOwner(long ownerId, String title) {
        long id = insert("ROOM", title, ListingStatus.ACTIVE, 40);
        jdbcTemplate.update("UPDATE listings SET owner_id = ? WHERE id = ?", ownerId, id);
        return id;
    }

    private void log(long listingId, String action, int daysAgo) {
        jdbcTemplate.update("""
                INSERT INTO moderation_logs (listing_id, admin_id, action, created_at)
                VALUES (?, 3, ?, NOW() - make_interval(days => ?))""", listingId, action, daysAgo);
    }

    private void createdFromMidnight(long id, String offset) {
        jdbcTemplate.update("""
                UPDATE listings
                SET created_at = date_trunc('day', NOW() AT TIME ZONE 'Asia/Phnom_Penh') AT TIME ZONE 'Asia/Phnom_Penh'
                                 + CAST(? AS interval)
                WHERE id = ?""", offset, id);
    }

    private Map<FlagType, Long> submittedFlags() {
        return adminListingMapper.countSubmittedFlags().stream()
                .collect(Collectors.toMap(FlagCount::getFlagType, FlagCount::getCount));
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
