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
import com.julnow.listing.model.dto.request.listing.ModerationRequest;
import com.julnow.listing.service.service.AdminListingService;

// Two admins decide on the same listing at once. Both need a real commit, so nothing is rolled back here
// and the test deletes its own listing at the end
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TwoAdminsTest {

    private static final long FIRST_ADMIN = 3;
    private static final long SECOND_ADMIN = 4;

    @Autowired
    private AdminListingService adminListingService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long id;

    @BeforeEach
    void addListing() {
        id = TestListings.insert(jdbcTemplate, "ROOM", "Two admins test", "PENDING_REVIEW", 0);
    }

    @AfterEach
    void deleteListing() {
        jdbcTemplate.update("DELETE FROM listings WHERE id = ?", id);
    }

    @Test
    void secondAdminWaitsAndGets409() {
        CompletableFuture<?> second = transactionTemplate.execute(status -> {
            adminListingService.moderate(FIRST_ADMIN, id, new ModerationRequest("REQUEST_CHANGES", "Add real photos"));
            CompletableFuture<?> waiting = CompletableFuture.supplyAsync(() ->
                    adminListingService.moderate(SECOND_ADMIN, id, new ModerationRequest("APPROVE", null)));
            // Still waiting for the row, the first admin has not committed
            assertThrows(TimeoutException.class, () -> waiting.get(1, TimeUnit.SECONDS));
            return waiting;
        });

        ExecutionException error = assertThrows(ExecutionException.class, () -> second.get(10, TimeUnit.SECONDS));

        assertEquals("STATUS_INVALID", assertInstanceOf(ApiException.class, error.getCause()).getCode());
        assertEquals("CHANGES_REQUESTED",
                jdbcTemplate.queryForObject("SELECT status FROM listings WHERE id = ?", String.class, id));
        assertEquals(FIRST_ADMIN,
                jdbcTemplate.queryForObject("SELECT admin_id FROM moderation_logs WHERE listing_id = ?", Long.class, id));
    }
}
