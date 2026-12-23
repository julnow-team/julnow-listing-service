package com.julnow.listing.mapper.listing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

import com.julnow.listing.TestListings;
import com.julnow.listing.model.listing.ListingStatus;

// Against the local Postgres, every test is rolled back
@MybatisTest
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class OwnerListingMapperTest {

    // TestListings.insert uses owner 7
    private static final long OWNER = 7;
    private static final long OTHER_OWNER = 990002;

    @Autowired
    private OwnerListingMapper ownerListingMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void anotherOwnerFindsNothing() {
        long id = TestListings.insert(jdbcTemplate, "ROOM", "Room", "CHANGES_REQUESTED", 0);

        assertTrue(ownerListingMapper.findById(id, OTHER_OWNER).isEmpty());
        assertTrue(ownerListingMapper.lockStatus(id, OTHER_OWNER).isEmpty());
        assertEquals(0, ownerListingMapper.resubmit(id, OTHER_OWNER));
        assertEquals(0, ownerListingMapper.countAll(OTHER_OWNER, null));
    }

    @Test
    void lockReadsStatusThenCodes() {
        long id = TestListings.insert(jdbcTemplate, "CAR", "Car", "PAUSED", 0);

        assertEquals(ListingStatus.PAUSED, ownerListingMapper.lockStatus(id, OWNER).orElseThrow());
        var state = ownerListingMapper.findCurrentType(id);
        assertEquals("TRAVEL", state.getCategory());
        assertEquals("CAR", state.getSubcategory());
    }

    // The status is checked in the UPDATE itself
    @Test
    void resubmitChangesOnlyChangesRequested() {
        long active = TestListings.insert(jdbcTemplate, "ROOM", "Room", "ACTIVE", 0);
        long asked = TestListings.insert(jdbcTemplate, "ROOM", "Room", "CHANGES_REQUESTED", 0);

        assertEquals(0, ownerListingMapper.resubmit(active, OWNER));
        assertEquals(1, ownerListingMapper.resubmit(asked, OWNER));
    }
}
