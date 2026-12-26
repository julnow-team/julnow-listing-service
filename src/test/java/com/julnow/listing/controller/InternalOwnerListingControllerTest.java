package com.julnow.listing.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.listing.TestListings;
import com.julnow.listing.client.AuthClient;
import com.julnow.listing.client.OwnerPlan;
import com.julnow.listing.common.ApiException;

// The billing pause and reinstate against the local Postgres. Every test is rolled back
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class InternalOwnerListingControllerTest {

    private static final long OWNER = 990004;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private AuthClient authClient;

    @Value("${julnow.internal.secret}")
    private String secret;

    @Test
    void pauseTakesOnlyTheActiveOnes() throws Exception {
        plan("EXPIRED", 0);
        long active = insert("ACTIVE", null);
        long pending = insert("PENDING_REVIEW", null);
        long byAdmin = insert("PAUSED", "ADMIN");
        long other = TestListings.insert(jdbcTemplate, "ROOM", "Other owner", "ACTIVE", 1);

        changed("pause", 1);
        changed("pause", 0);

        assertRow(active, "PAUSED BILLING");
        assertRow(pending, "PENDING_REVIEW -");
        assertRow(byAdmin, "PAUSED ADMIN");
        assertRow(other, "ACTIVE -");
    }

    @Test
    void pauseDoesNothingWhileThePlanIsNotExpired() throws Exception {
        long active = insert("ACTIVE", null);
        for (String planStatus : new String[] {"TRIALING", "ACTIVE", "PAST_DUE", "CANCELED", null}) {
            plan(planStatus, 0);
            changed("pause", 0);
        }
        assertRow(active, "ACTIVE -");
    }

    @Test
    void reinstateTakesTheOldestBillingOnesUpToTheLimit() throws Exception {
        plan("ACTIVE", 3);
        insert("ACTIVE", null);
        long byAdmin = insert("PAUSED", "ADMIN");
        long first = insert("PAUSED", "BILLING");
        long second = insert("PAUSED", "BILLING");
        long third = insert("PAUSED", "BILLING");

        changed("reinstate", 2);
        changed("reinstate", 0);

        assertRow(byAdmin, "PAUSED ADMIN");
        assertRow(first, "ACTIVE -");
        assertRow(second, "ACTIVE -");
        assertRow(third, "PAUSED BILLING");
    }

    @Test
    void reinstateWithoutAPlanOrOverTheLimitDoesNothing() throws Exception {
        long paused = insert("PAUSED", "BILLING");
        plan("EXPIRED", 0);
        changed("reinstate", 0);

        // Already more ACTIVE than the plan allows
        insert("ACTIVE", null);
        insert("ACTIVE", null);
        plan("ACTIVE", 1);
        changed("reinstate", 0);

        assertRow(paused, "PAUSED BILLING");
    }

    @Test
    void nothingChangesWhenAuthIsDown() throws Exception {
        when(authClient.getPlan(OWNER)).thenThrow(
                new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AUTH_SERVICE_UNAVAILABLE", "Down"));
        long active = insert("ACTIVE", null);
        long paused = insert("PAUSED", "BILLING");

        for (String action : List.of("pause", "reinstate")) {
            call(action, secret)
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.code").value("AUTH_SERVICE_UNAVAILABLE"));
        }
        assertRow(active, "ACTIVE -");
        assertRow(paused, "PAUSED BILLING");
    }

    @Test
    void onlyTheSecretOpensThem() throws Exception {
        for (String action : List.of("pause", "reinstate")) {
            String path = "/internal/owners/" + OWNER + "/listings/" + action;

            mockMvc.perform(post(path))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
            call(action, secret + "x").andExpect(status().isForbidden());
            mockMvc.perform(post(path).header("X-User-Id", OWNER).header("X-User-Role", "OWNER"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        verifyNoInteractions(authClient);
    }

    private void plan(String planStatus, int limit) {
        reset(authClient);
        when(authClient.getPlan(OWNER)).thenReturn(new OwnerPlan(OWNER, planStatus, limit));
    }

    private long insert(String listingStatus, String reason) {
        long id = TestListings.insert(jdbcTemplate, "ROOM", "Billing test", listingStatus, 1);
        jdbcTemplate.update("UPDATE listings SET owner_id = ?, pause_reason = ? WHERE id = ?", OWNER, reason, id);
        return id;
    }

    private ResultActions call(String action, String sent) throws Exception {
        return mockMvc.perform(post("/internal/owners/" + OWNER + "/listings/" + action)
                .header("X-Internal-Secret", sent));
    }

    private void changed(String action, int expected) throws Exception {
        call(action, secret)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.changed").value(expected));
    }

    private void assertRow(long id, String expected) {
        assertEquals(expected, jdbcTemplate.queryForObject(
                "SELECT status || ' ' || COALESCE(pause_reason, '-') FROM listings WHERE id = ?", String.class, id));
    }
}
