package com.julnow.listing.service.serviceImpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;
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
import com.julnow.listing.model.dto.request.listing.ListingRequest;
import com.julnow.listing.model.dto.response.listing.MyListingDetailResponse;
import com.julnow.listing.service.service.OwnerListingService;

// Two edits of one listing at once, the first changes the subcategory. Both need a real commit,
// so nothing is rolled back here and the test deletes its own listing at the end
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TwoOwnerEditsTest {

    // TestListings.insert uses owner 7
    private static final long OWNER = 7;

    @Autowired
    private OwnerListingService ownerListingService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long id;

    @BeforeEach
    void addListing() {
        id = TestListings.insert(jdbcTemplate, "ROOM", "Two edits test", "ACTIVE", 0);
    }

    @AfterEach
    void deleteListing() {
        jdbcTemplate.update("DELETE FROM listings WHERE id = ?", id);
    }

    @Test
    void secondEditWaitsAndIsSaved() throws Exception {
        CompletableFuture<MyListingDetailResponse> second = transactionTemplate.execute(status -> {
            ownerListingService.update(OWNER, id, edit("CONDO", "First edit"));
            CompletableFuture<MyListingDetailResponse> waiting = CompletableFuture.supplyAsync(() ->
                    ownerListingService.update(OWNER, id, edit("APARTMENT", "Second edit")));
            // Still waiting for the row, the first edit has not committed
            assertThrows(TimeoutException.class, () -> waiting.get(1, TimeUnit.SECONDS));
            return waiting;
        });

        MyListingDetailResponse saved = second.get(10, TimeUnit.SECONDS);
        assertEquals("Second edit", saved.title());
        assertEquals("APARTMENT", saved.subcategory());
    }

    private static ListingRequest edit(String subcategory, String title) {
        return new ListingRequest(subcategory, title, "Text", BigDecimal.TEN, null, null, null, null, null, null,
                "Phnom Penh", null, null, null, null, null, null, null, null);
    }
}
