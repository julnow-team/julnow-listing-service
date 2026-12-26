package com.julnow.listing.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.DatabasePopulatorUtils;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// Adds demo listings to the local database. Never runs on staging or prod
@Component
@Profile("dev & !staging & !prod")
public class ListingSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ListingSeeder.class);

    private final JdbcTemplate jdbcTemplate;

    public ListingSeeder(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // Any listing means the data is already there, or someone added their own
        Boolean hasListings = jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM listings)", Boolean.class);
        if (!Boolean.TRUE.equals(hasListings)) {
            runScript("db/dev/seed_listings.sql");
            log.info("Added the demo listings");
        }
        // Also for a table with data: these scripts check the title of each listing
        runScript("db/dev/seed_flagged_listings.sql");
        runScript("db/dev/seed_trial_owner_listings.sql");
        runScript("db/dev/seed_billing_owner_listings.sql");
    }

    private void runScript(String path) {
        ResourceDatabasePopulator script = new ResourceDatabasePopulator(
                false, false, "UTF-8", new ClassPathResource(path));
        DatabasePopulatorUtils.execute(script, jdbcTemplate.getDataSource());
    }
}
