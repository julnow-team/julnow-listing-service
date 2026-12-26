package com.julnow.listing.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.listing.TestListings;
import com.julnow.listing.client.AuthClient;
import com.julnow.listing.client.OwnerPlan;
import com.julnow.listing.common.ApiException;

// The plan limit and the pause reason on the admin and owner endpoints. Every test is rolled back
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ListingPlanLimitTest {

    private static final long OWNER = 990003;

    private static final String APPROVE = "{\"action\": \"APPROVE\"}";

    private static final String ROOM = """
            { "subcategory": "ROOM", "title": "Plan test room", "description": "Quiet room", "price": 250,
              "province": "Phnom Penh" }""";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private AuthClient authClient;

    @BeforeEach
    void runningPlan() {
        limit(5);
    }

    @ParameterizedTest
    @ValueSource(ints = {5, 10})
    void approveStopsAtTheLimit(int limit) throws Exception {
        limit(limit);
        for (int i = 1; i < limit; i++) {
            insert("ACTIVE");
        }
        long last = insert("PENDING_REVIEW");
        long tooMany = insert("PENDING_REVIEW");

        moderate(last, APPROVE).andExpect(status().isOk());

        expect(moderate(tooMany, APPROVE), 409, "LISTING_LIMIT");
        assertRow(tooMany, "PENDING_REVIEW", null);
    }

    @Test
    void approveNeedsARunningPlan() throws Exception {
        limit(0);
        long pending = insert("PENDING_REVIEW");
        long paused = insert("PAUSED");

        expect(moderate(pending, APPROVE), 403, "PLAN_REQUIRED");
        expect(moderate(paused, APPROVE), 403, "PLAN_REQUIRED");
        assertRow(pending, "PENDING_REVIEW", null);
        assertRow(paused, "PAUSED", "ADMIN");
    }

    @Test
    void approveChangesNothingWhenAuthIsDown() throws Exception {
        authDown();
        long id = insert("PENDING_REVIEW");
        TestListings.addFlag(jdbcTemplate, id, "BANNED_PHONE", null, false);

        expect(moderate(id, APPROVE), 503, "AUTH_SERVICE_UNAVAILABLE");

        assertRow(id, "PENDING_REVIEW", null);
        assertEquals(1, count("listing_flags WHERE NOT resolved AND listing_id = " + id));
        assertEquals(0, count("moderation_logs WHERE listing_id = " + id));
    }

    @Test
    void statusIsCheckedBeforeThePlan() throws Exception {
        authDown();

        expect(moderate(insert("REJECTED"), APPROVE), 409, "STATUS_INVALID");
        verifyNoInteractions(authClient);
    }

    @Test
    void otherActionsDoNotAskAuth() throws Exception {
        authDown();

        moderate(insert("ACTIVE"), body("PAUSE")).andExpect(status().isOk());
        moderate(insert("PENDING_REVIEW"), body("REQUEST_CHANGES")).andExpect(status().isOk());
        moderate(insert("ACTIVE"), body("REJECT")).andExpect(status().isOk());
        verifyNoInteractions(authClient);
    }

    @Test
    void adminPauseAndReactivateSetAndClearTheReason() throws Exception {
        long id = insert("ACTIVE");

        moderate(id, body("PAUSE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pauseReason").value("ADMIN"));
        assertRow(id, "PAUSED", "ADMIN");
        send(get("/api/listings/mine/" + id), null).andExpect(jsonPath("$.pauseReason").value("ADMIN"));
        send(get("/api/listings/mine"), null).andExpect(jsonPath("$.items[0].pauseReason").value("ADMIN"));

        moderate(id, APPROVE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pauseReason").isEmpty());
        assertRow(id, "ACTIVE", null);
        verify(authClient).getPlan(OWNER);
    }

    @Test
    void reactivateClearsBilling() throws Exception {
        long id = insert("PAUSED");
        jdbcTemplate.update("UPDATE listings SET pause_reason = 'BILLING' WHERE id = ?", id);

        moderate(id, APPROVE).andExpect(status().isOk());

        assertRow(id, "ACTIVE", null);
    }

    // None of these may leave PAUSED or touch the reason
    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "BILLING"})
    void pausedListingStaysAsItIs(String reason) throws Exception {
        long id = insert("PAUSED");
        jdbcTemplate.update("UPDATE listings SET pause_reason = ? WHERE id = ?", reason, id);

        expect(moderate(id, body("REJECT")), 409, "STATUS_INVALID");
        expect(moderate(id, body("REQUEST_CHANGES")), 409, "STATUS_INVALID");
        expect(moderate(id, body("PAUSE")), 409, "STATUS_INVALID");
        expect(send(put("/api/listings/" + id), ROOM), 409, "STATUS_INVALID");
        expect(send(post("/api/listings/" + id + "/resubmit"), null), 409, "STATUS_INVALID");
        expect(send(put("/api/listings/" + id + "/photos/order"), "{\"photoIds\": []}"), 409, "STATUS_INVALID");

        assertRow(id, "PAUSED", reason);
    }

    @Test
    void createNeedsAPlanWithRoom() throws Exception {
        limit(0);
        expect(send(post("/api/listings"), ROOM), 403, "PLAN_REQUIRED");

        limit(1);
        insert("ACTIVE");
        expect(send(post("/api/listings"), ROOM), 409, "LISTING_LIMIT");

        authDown();
        expect(send(post("/api/listings"), ROOM), 503, "AUTH_SERVICE_UNAVAILABLE");

        assertEquals(1, count("listings WHERE owner_id = " + OWNER));
    }

    // Listings in review don't count
    @Test
    void createCountsOnlyActive() throws Exception {
        limit(1);
        insert("PENDING_REVIEW");
        insert("PAUSED");

        send(post("/api/listings"), ROOM).andExpect(status().isCreated());
    }

    @Test
    void wrongBodyDoesNotAskAuth() throws Exception {
        expect(send(post("/api/listings"), "{}"), 400, "VALIDATION_FAILED");
        expect(send(post("/api/listings"), ROOM.replace("ROOM", "NOPE")), 400, "VALIDATION_FAILED");
        verifyNoInteractions(authClient);
    }

    @Test
    void resubmitNeedsAPlanWithRoom() throws Exception {
        long id = insert("CHANGES_REQUESTED");
        String path = "/api/listings/" + id + "/resubmit";

        limit(0);
        expect(send(post(path), null), 403, "PLAN_REQUIRED");
        limit(1);
        insert("ACTIVE");
        expect(send(post(path), null), 409, "LISTING_LIMIT");
        authDown();
        expect(send(post(path), null), 503, "AUTH_SERVICE_UNAVAILABLE");
        assertRow(id, "CHANGES_REQUESTED", null);

        limit(2);
        send(post(path), null).andExpect(status().isOk());
        assertRow(id, "PENDING_REVIEW", null);
    }

    @Test
    void resubmitChecksTheListingBeforeThePlan() throws Exception {
        authDown();

        expect(send(post("/api/listings/0/resubmit"), null), 404, "LISTING_NOT_FOUND");
        expect(send(post("/api/listings/" + insert("ACTIVE") + "/resubmit"), null), 409, "STATUS_INVALID");
        verifyNoInteractions(authClient);
    }

    @Test
    void editDoesNotAskAuth() throws Exception {
        authDown();

        send(put("/api/listings/" + insert("ACTIVE")), ROOM).andExpect(status().isOk());
        verifyNoInteractions(authClient);
    }

    private void limit(int limit) {
        reset(authClient);
        when(authClient.getPlan(anyLong()))
                .thenAnswer(call -> new OwnerPlan(call.getArgument(0), "ACTIVE", limit));
    }

    private void authDown() {
        reset(authClient);
        when(authClient.getPlan(anyLong())).thenThrow(
                new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AUTH_SERVICE_UNAVAILABLE", "Down"));
    }

    private long insert(String listingStatus) {
        long id = TestListings.insert(jdbcTemplate, "ROOM", "Plan test", listingStatus, 1);
        jdbcTemplate.update("UPDATE listings SET owner_id = ? WHERE id = ?", OWNER, id);
        return id;
    }

    private static String body(String action) {
        return "{\"action\": \"" + action + "\", \"reason\": \"Check\"}";
    }

    private ResultActions moderate(long id, String body) throws Exception {
        return mockMvc.perform(post("/api/admin/listings/" + id + "/moderation")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .header("X-User-Id", "3")
                .header("X-User-Role", "ADMIN")
                .header("X-User-Permissions", "LISTINGS_MODERATE"));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        request.header("X-User-Id", OWNER).header("X-User-Role", "OWNER");
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    private static void expect(ResultActions result, int status, String code) throws Exception {
        result.andExpect(status().is(status)).andExpect(jsonPath("$.code").value(code));
    }

    private void assertRow(long id, String listingStatus, String reason) {
        assertEquals(listingStatus + " " + reason, jdbcTemplate.queryForObject(
                "SELECT status || ' ' || COALESCE(pause_reason, 'null') FROM listings WHERE id = ?", String.class, id));
    }

    private int count(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }
}
