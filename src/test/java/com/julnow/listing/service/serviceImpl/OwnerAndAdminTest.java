package com.julnow.listing.service.serviceImpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import com.julnow.listing.TestListings;
import com.julnow.listing.common.ApiException;
import com.julnow.listing.model.dto.request.listing.ListingRequest;
import com.julnow.listing.model.dto.request.listing.ModerationRequest;
import com.julnow.listing.service.service.AdminListingService;
import com.julnow.listing.service.service.OwnerListingService;

// The owner edits while an admin rejects. Both need a real commit, so nothing is rolled back here
// and the test deletes its own listing at the end
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OwnerAndAdminTest {

    private static final long ADMIN = 3;
    // TestListings.insert uses owner 7
    private static final long OWNER = 7;

    @Autowired
    private AdminListingService adminListingService;

    @Autowired
    private OwnerListingService ownerListingService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long id;

    @BeforeEach
    void addListing() {
        id = TestListings.insert(jdbcTemplate, "ROOM", "Owner and admin test", "ACTIVE", 0);
    }

    @AfterEach
    void deleteListing() {
        jdbcTemplate.update("DELETE FROM listings WHERE id = ?", id);
    }

    @Test
    void ownerWaitsForTheAdminAndGets409() {
        ListingRequest edit = new ListingRequest("ROOM", "Edited", "Text", BigDecimal.TEN, null, null, null,
                null, null, null, "Phnom Penh", null, null, null, null, null, null, null, null);

        CompletableFuture<?> owner = transactionTemplate.execute(status -> {
            adminListingService.moderate(ADMIN, id, new ModerationRequest("REJECT", "Not allowed"));
            CompletableFuture<?> waiting = CompletableFuture.supplyAsync(() ->
                    ownerListingService.update(OWNER, id, edit));
            // Still waiting for the row, the admin has not committed
            assertThrows(TimeoutException.class, () -> waiting.get(1, TimeUnit.SECONDS));
            return waiting;
        });

        ExecutionException error = assertThrows(ExecutionException.class, () -> owner.get(10, TimeUnit.SECONDS));
        assertEquals("STATUS_INVALID", assertInstanceOf(ApiException.class, error.getCause()).getCode());
        assertEquals("Owner and admin test", jdbcTemplate.queryForObject(
                "SELECT title FROM listings WHERE id = ?", String.class, id));
    }
}
