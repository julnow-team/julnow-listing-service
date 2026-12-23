package com.julnow.listing.mapper.listing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.julnow.listing.TestListings;
import com.julnow.listing.model.listing.FlagType;
import com.julnow.listing.model.listing.ListingFlag;
import com.julnow.listing.model.listing.ModerationAction;
import com.julnow.listing.model.listing.ModerationLog;

// Runs against the local Postgres, every test is rolled back
@MybatisTest
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ModerationMapperTest {

    @Autowired
    private ModerationMapper moderationMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long listing;
    private long otherListing;

    @BeforeEach
    void addListings() {
        listing = TestListings.insert(jdbcTemplate, "ROOM", "Room", "PENDING_REVIEW", 1);
        otherListing = TestListings.insert(jdbcTemplate, "ROOM", "Other room", "PENDING_REVIEW", 1);
    }

    @Test
    void onlyUnresolvedFlags() {
        TestListings.addFlag(jdbcTemplate, listing, "PRICE_TOO_HIGH", "{\"percentAboveAverage\": 41}", false);
        TestListings.addFlag(jdbcTemplate, listing, "BANNED_PHONE", null, true);
        TestListings.addFlag(jdbcTemplate, otherListing, "DUPLICATE_PHOTOS", null, false);

        List<ListingFlag> flags = moderationMapper.findUnresolvedFlags(List.of(listing));

        assertEquals(1, flags.size());
        assertNotNull(flags.get(0).getId());
        assertEquals(listing, flags.get(0).getListingId());
        assertEquals(FlagType.PRICE_TOO_HIGH, flags.get(0).getFlagType());
        assertEquals("{\"percentAboveAverage\": 41}", flags.get(0).getDetail());
        assertEquals(2, moderationMapper.findUnresolvedFlags(List.of(listing, otherListing)).size());
    }

    @Test
    void resolveOnlyTheFlagsOfOneListing() {
        TestListings.addFlag(jdbcTemplate, listing, "PRICE_TOO_HIGH", null, false);
        TestListings.addFlag(jdbcTemplate, listing, "BANNED_PHONE", null, false);
        TestListings.addFlag(jdbcTemplate, otherListing, "BANNED_PHONE", null, false);

        moderationMapper.resolveFlags(listing);

        assertTrue(moderationMapper.findUnresolvedFlags(List.of(listing)).isEmpty());
        assertEquals(1, moderationMapper.findUnresolvedFlags(List.of(otherListing)).size());
    }

    @Test
    void logsNewestFirst() {
        moderationMapper.insertLog(listing, 3L, ModerationAction.REQUEST_CHANGES, "Add real photos");
        moderationMapper.insertLog(listing, 4L, ModerationAction.APPROVE, null);
        moderationMapper.insertLog(otherListing, 5L, ModerationAction.REJECT, "Fake");
        // The second row becomes the oldest
        jdbcTemplate.update("UPDATE moderation_logs SET created_at = NOW() - INTERVAL '1 day' WHERE admin_id = 4 AND listing_id = ?",
                listing);

        List<ModerationLog> logs = moderationMapper.findLogs(listing);

        assertEquals(List.of(3L, 4L), logs.stream().map(ModerationLog::getAdminId).toList());
        assertEquals(ModerationAction.REQUEST_CHANGES, logs.get(0).getAction());
        assertEquals("Add real photos", logs.get(0).getReason());
        assertNotNull(logs.get(0).getCreatedAt());
        assertNull(logs.get(1).getReason());
    }

    @Test
    void unknownFlagTypeIsRejected() {
        assertThrows(DataIntegrityViolationException.class,
                () -> TestListings.addFlag(jdbcTemplate, listing, "OTHER", null, false));
    }

    @Test
    void unknownActionIsRejected() {
        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                "INSERT INTO moderation_logs (listing_id, admin_id, action) VALUES (?, 3, 'DELETE')", listing));
    }
}
