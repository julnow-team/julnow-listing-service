package com.julnow.listing.service.serviceImpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
import com.julnow.listing.service.service.WishlistService;

// A user saves a listing while it is being paused. Both need a real commit,
// so nothing is rolled back here and the test deletes its own listing at the end
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SaveAndPauseTest {

    private static final long USER = 990001;

    @Autowired
    private WishlistService wishlistService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long id;

    @BeforeEach
    void addListing() {
        id = TestListings.insert(jdbcTemplate, "ROOM", "Save and pause test", "ACTIVE", 0);
    }

    @AfterEach
    void deleteListing() {
        jdbcTemplate.update("DELETE FROM listings WHERE id = ?", id);
    }

    @Test
    void saveWaitsForThePauseAndIs404() {
        CompletableFuture<Void> save = transactionTemplate.execute(status -> {
            jdbcTemplate.update("UPDATE listings SET status = 'PAUSED', pause_reason = 'ADMIN' WHERE id = ?", id);
            CompletableFuture<Void> waiting = CompletableFuture.runAsync(() -> wishlistService.save(USER, id));
            // Still waiting for the row, the pause has not committed
            assertThrows(TimeoutException.class, () -> waiting.get(1, TimeUnit.SECONDS));
            return waiting;
        });

        ExecutionException e = assertThrows(ExecutionException.class, () -> save.get(10, TimeUnit.SECONDS));
        assertEquals("LISTING_NOT_FOUND", assertInstanceOf(ApiException.class, e.getCause()).getCode());
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM wishlists WHERE listing_id = ?", Integer.class, id));
    }
}
