package com.julnow.listing.service.serviceImpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import com.julnow.listing.TestListings;
import com.julnow.listing.client.AuthClient;
import com.julnow.listing.client.OwnerPlan;
import com.julnow.listing.common.ApiException;
import com.julnow.listing.model.dto.request.listing.ModerationRequest;
import com.julnow.listing.service.service.AdminListingService;
import com.julnow.listing.service.service.BillingPauseService;

// Changes of one owner at the same time. They need real commits, so nothing is rolled back here
// and the test deletes its own listings at the end
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PlanLimitParallelTest {

    private static final long OWNER = 990005;
    private static final ModerationRequest APPROVE = new ModerationRequest("APPROVE", null);

    @Autowired
    private AdminListingService adminListingService;

    @Autowired
    private BillingPauseService billingPauseService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private AuthClient authClient;

    @BeforeEach
    void planWithTwoListings() {
        deleteListings();
        when(authClient.getPlan(OWNER)).thenReturn(new OwnerPlan(OWNER, "ACTIVE", 2));
    }

    @AfterEach
    void deleteListings() {
        jdbcTemplate.update("DELETE FROM listings WHERE owner_id = ?", OWNER);
    }

    @Test
    void twoApprovalsAtTheLastPlaceGiveOneActive() {
        insert("ACTIVE", null);
        long first = insert("PENDING_REVIEW", null);
        long second = insert("PENDING_REVIEW", null);

        CompletableFuture<?> other = transactionTemplate.execute(status -> {
            adminListingService.moderate(3L, first, APPROVE);
            CompletableFuture<?> waiting = CompletableFuture.supplyAsync(() ->
                    adminListingService.moderate(4L, second, APPROVE));
            // Still waiting for the owner lock
            assertThrows(TimeoutException.class, () -> waiting.get(1, TimeUnit.SECONDS));
            return waiting;
        });

        ExecutionException error = assertThrows(ExecutionException.class, () -> other.get(10, TimeUnit.SECONDS));
        assertEquals("LISTING_LIMIT", assertInstanceOf(ApiException.class, error.getCause()).getCode());
        assertEquals(2, countActive());
    }

    // With the row lock before the owner lock, Postgres would end one of the two with a deadlock
    @Test
    void approveAndReinstateOfTheSameListingDoNotDeadlock() throws Exception {
        // A slow auth answer, so both calls are in the middle at the same time
        when(authClient.getPlan(OWNER)).thenAnswer(call -> {
            Thread.sleep(100);
            return new OwnerPlan(OWNER, "ACTIVE", 2);
        });

        for (int i = 0; i < 10; i++) {
            long id = insert("PAUSED", "BILLING");

            CompletableFuture<?> approve = CompletableFuture.supplyAsync(() ->
                    adminListingService.moderate(3L, id, APPROVE));
            CompletableFuture<?> reinstate = CompletableFuture.supplyAsync(() -> billingPauseService.reinstate(OWNER));

            reinstate.get(10, TimeUnit.SECONDS);
            try {
                approve.get(10, TimeUnit.SECONDS);
            } catch (ExecutionException e) {
                // Reinstate was first, so there is nothing left to approve
                assertEquals("STATUS_INVALID", assertInstanceOf(ApiException.class, e.getCause()).getCode());
            }
            assertEquals(1, countActive());
            jdbcTemplate.update("DELETE FROM listings WHERE id = ?", id);
        }
    }

    private long insert(String status, String reason) {
        long id = TestListings.insert(jdbcTemplate, "ROOM", "Parallel plan test", status, 0);
        jdbcTemplate.update("UPDATE listings SET owner_id = ?, pause_reason = ? WHERE id = ?", OWNER, reason, id);
        return id;
    }

    private int countActive() {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM listings WHERE owner_id = ? AND status = 'ACTIVE'", Integer.class, OWNER);
    }
}
