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

        assertEquals(11, count("listings"));
        assertEquals(9, count("listings WHERE status = 'ACTIVE'"));
        assertEquals(6, count("property_details"));
        assertEquals(3, count("vehicle_details"));
        assertEquals(27, count("listing_photos"));
    }

    @Test
    void tableWithAListingIsLeftAlone() {
        TestListings.insert(jdbcTemplate, "ROOM", "My own room", "ACTIVE", 1);

        new ListingSeeder(jdbcTemplate).run(null);

        assertEquals(1, count("listings"));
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
