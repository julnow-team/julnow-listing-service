package com.julnow.listing.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;

import com.julnow.listing.TestListings;

// Runs against the local Postgres. The delete below is rolled back too
@MybatisTest
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ListingSeederTest {

    private static final String CONDO = "Condo near Olympic Stadium";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void emptyTable() {
        jdbcTemplate.update("DELETE FROM listings");
    }

    @Test
    void secondRunAddsNothing() {
        ListingSeeder seeder = new ListingSeeder(jdbcTemplate);

        seeder.run(null);
        seeder.run(null);

        assertEquals(20, count("listings"));
        assertEquals(16, count("listings WHERE status = 'ACTIVE'"));
        assertEquals(5, count("listings WHERE status = 'ACTIVE' AND owner_id = 1002"));
        assertEquals(1, count("listings WHERE status = 'PAUSED' AND pause_reason = 'ADMIN'"));
        assertEquals(13, count("property_details"));
        assertEquals(5, count("vehicle_details"));
        assertEquals(53, count("listing_photos"));
        assertEquals(3, count("listing_flags"));
    }

    @Test
    void tableWithAListingGetsOnlyTheExtraOnes() {
        long id = TestListings.insert(jdbcTemplate, "ROOM", "My own room", "ACTIVE", 1);
        String before = rowOf(id);
        ListingSeeder seeder = new ListingSeeder(jdbcTemplate);

        seeder.run(null);
        seeder.run(null);

        assertEquals(10, count("listings"));
        assertEquals(2, count("listings WHERE status = 'PENDING_REVIEW'"));
        assertEquals(3, count("listing_flags"));
        assertEquals(before, rowOf(id));
    }

    // The condo is there already (an admin approved it), so it gets no new flag
    @Test
    void onlyTheMissingFlaggedListingIsAdded() {
        long condo = TestListings.insert(jdbcTemplate, "CONDO", CONDO, "ACTIVE", 1);

        new ListingSeeder(jdbcTemplate).run(null);

        assertEquals(9, count("listings"));
        assertEquals(0, count("listing_flags WHERE listing_id = " + condo));
        assertEquals(2, count("listing_flags"));
    }

    @Test
    void duplicatePhotosFlagPointsToTheCondo() {
        new ListingSeeder(jdbcTemplate).run(null);

        Long condo = jdbcTemplate.queryForObject("SELECT id FROM listings WHERE title = ?", Long.class, CONDO);
        Long matched = jdbcTemplate.queryForObject("""
                SELECT (detail::json ->> 'matchedListingId')::bigint
                FROM listing_flags WHERE flag_type = 'DUPLICATE_PHOTOS'""", Long.class);
        assertEquals(condo, matched);
    }

    @Test
    void onlyInTheDevProfile() {
        assertEquals(1, seedersWith("dev"));
        assertEquals(0, seedersWith(""));
        assertEquals(0, seedersWith("staging"));
        assertEquals(0, seedersWith("prod"));
        assertEquals(0, seedersWith("dev,prod"));
        assertEquals(0, seedersWith("dev,staging"));
    }

    private int count(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private String rowOf(long id) {
        return jdbcTemplate.queryForObject("SELECT l::text FROM listings l WHERE id = ?", String.class, id);
    }

    private static int seedersWith(String profiles) {
        int[] found = new int[1];
        new ApplicationContextRunner()
                .withPropertyValues("spring.profiles.active=" + profiles)
                .withBean(JdbcTemplate.class, () -> mock(JdbcTemplate.class))
                .withUserConfiguration(ListingSeeder.class)
                .run(context -> found[0] = context.getBeansOfType(ListingSeeder.class).size());
        return found[0];
    }
}
