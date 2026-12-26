package com.julnow.listing.controller;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.listing.TestListings;
import com.julnow.listing.client.AuthClient;
import com.julnow.listing.client.OwnerPlan;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// Admin review of listings against the local Postgres. Every test is rolled back
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminListingControllerTest {

    private static final String LIST = "/api/admin/listings";
    private static final String APPROVE = "{\"action\": \"APPROVE\"}";
    private static final String REJECT = "{\"action\": \"REJECT\", \"reason\": \"Fake listing\"}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private AuthClient authClient;

    private long id;

    @BeforeEach
    void addListing() {
        when(authClient.getPlan(anyLong()))
                .thenAnswer(call -> new OwnerPlan(call.getArgument(0), "ACTIVE", 100));
        id = TestListings.insert(jdbcTemplate, "ROOM", "T31x Room", "PENDING_REVIEW", 1);
        TestListings.addFlag(jdbcTemplate, id, "PRICE_TOO_HIGH",
                "{\"percentAboveAverage\": 43, \"areaAveragePrice\": 315}", false);
        TestListings.addFlag(jdbcTemplate, id, "BANNED_PHONE", null, false);
    }

    @Test
    void listWithFilters() throws Exception {
        TestListings.insert(jdbcTemplate, "CAR", "T31x Car", "PENDING_REVIEW", 1);

        mockMvc.perform(admin(get(LIST + "?q=t31x&status=PENDING_REVIEW&category=RENTAL&flagged=true&sort=oldest")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title").value(contains("T31x Room")))
                .andExpect(jsonPath("$.items[0].code").value("JN-" + id))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
        mockMvc.perform(admin(get(LIST + "?q=JN-" + id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(id));
    }

    @Test
    void emptyFiltersAreSkipped() throws Exception {
        mockMvc.perform(admin(get(LIST + "?q=&status=&category=&flagged=&sort=")))
                .andExpect(status().isOk());
    }

    // Same fields as docs/api-contract.md "Listings (T38)"
    @Test
    void listShapeMatchesTheContract() throws Exception {
        JsonNode body = read(get(LIST + "?q=t31x"));

        assertEquals(Set.of("items", "page", "size", "totalItems", "totalPages"), fieldNames(body));
        JsonNode item = body.get("items").get(0);
        assertEquals(Set.of("id", "code", "title", "category", "subcategory", "owner", "price", "priceUnit", "province",
                "status", "flags", "createdAt", "updatedAt"), fieldNames(item));
        assertTrue(item.get("owner").isNull());
        assertEquals("""
                [{"type":"PRICE_TOO_HIGH","percentAboveAverage":43},{"type":"BANNED_PHONE"}]""", item.get("flags").toString());
    }

    @Test
    void wrongListParametersAre400() throws Exception {
        for (String query : List.of("page=-1", "size=0", "size=51", "q=" + "a".repeat(101), "status=DRAFT",
                "status=active", "flagged=maybe", "sort=price")) {
            expectError(admin(get(LIST + "?" + query)), 400, "VALIDATION_FAILED");
        }
    }

    @Test
    void detailShapeMatchesTheContract() throws Exception {
        TestListings.addPhoto(jdbcTemplate, id, "https://img.test/1.jpg", 0);
        jdbcTemplate.update("INSERT INTO property_details (listing_id, bedrooms) VALUES (?, 1)", id);
        jdbcTemplate.update("INSERT INTO vehicle_details (listing_id, make) VALUES (?, 'Honda')", id);
        jdbcTemplate.update("INSERT INTO moderation_logs (listing_id, admin_id, action, reason) VALUES (?, 3, 'PAUSE', 'Check')", id);

        JsonNode body = read(get(LIST + "/" + id));

        assertEquals(Set.of("id", "code", "title", "description", "category", "subcategory", "status", "pauseReason",
                "price", "priceUnit", "province", "area", "address", "maxGuests", "contact", "property", "vehicle", "amenities",
                "photos", "owner", "level", "flags", "history", "createdAt", "updatedAt"), fieldNames(body));
        assertEquals(Set.of("name", "phone"), fieldNames(body.get("contact")));
        assertEquals("012345678", body.get("contact").get("phone").asString());
        assertEquals(Set.of("bedrooms", "bathrooms", "sizeM2", "floor", "facing", "furnished", "buildingAgeYears",
                "petFriendly", "bedType"), fieldNames(body.get("property")));
        assertEquals(Set.of("make", "model", "year", "spec"), fieldNames(body.get("vehicle")));
        assertEquals(Set.of("id", "url", "sortOrder", "duplicate"), fieldNames(body.get("photos").get(0)));
        assertEquals("[]", body.get("amenities").toString());
        assertTrue(body.get("owner").isNull());
        assertEquals("HIGH", body.get("level").asString());
        assertEquals("""
                [{"type":"PRICE_TOO_HIGH","percentAboveAverage":43,"areaAveragePrice":315},{"type":"BANNED_PHONE"}]""",
                body.get("flags").toString());
        JsonNode entry = body.get("history").get(0);
        assertEquals(Set.of("action", "reason", "adminName", "createdAt"), fieldNames(entry));
        assertTrue(entry.get("adminName").isNull());
    }

    @Test
    void missingAndTooBigId() throws Exception {
        expectError(admin(get(LIST + "/0")), 404, "LISTING_NOT_FOUND");
        expectError(admin(moderation(0, APPROVE)), 404, "LISTING_NOT_FOUND");
        expectError(admin(get(LIST + "/99999999999999999999")), 400, "VALIDATION_FAILED");
        expectError(admin(get(LIST + "/abc")), 404, "NOT_FOUND");
    }

    @Test
    void statsShapeMatchesTheContract() throws Exception {
        TestListings.resolveExistingFlags(jdbcTemplate);
        long mine = TestListings.insert(jdbcTemplate, "ROOM", "T31x Flagged", "PENDING_REVIEW", 0);
        TestListings.addFlag(jdbcTemplate, mine, "PRICE_TOO_HIGH",
                "{\"percentAboveAverage\": 43, \"areaAveragePrice\": 315}", false);
        TestListings.addFlag(jdbcTemplate, mine, "BANNED_PHONE", null, false);

        JsonNode body = read(get(LIST + "/stats"));

        assertEquals(Set.of("range", "activeListings", "pausedListings", "submissions", "casesFromSystem",
                "publishedFirstListing", "riskExceptions", "byStatus", "flaggedPending"), fieldNames(body));
        JsonNode submissions = body.get("submissions");
        assertEquals(Set.of("submitted", "flagged", "flags"), fieldNames(submissions));
        assertTrue(submissions.get("submitted").asInt() >= 1);
        assertTrue(submissions.get("flagged").asInt() >= 1);
        assertEquals(Set.of("type", "count"), fieldNames(submissions.get("flags").get(0)));
        // Only the two flags above are unresolved
        assertEquals(2, body.get("casesFromSystem").asInt());
        assertTrue(body.get("publishedFirstListing").isNumber());
        assertEquals(1, body.get("riskExceptions").size());
        JsonNode risk = body.get("riskExceptions").get(0);
        assertEquals(Set.of("listingId", "code", "title", "categoryCode", "subcategoryCode", "level", "flags"),
                fieldNames(risk));
        assertEquals(mine, risk.get("listingId").asLong());
        assertEquals("JN-" + mine, risk.get("code").asString());
        assertEquals("T31x Flagged", risk.get("title").asString());
        assertEquals("RENTAL", risk.get("categoryCode").asString());
        assertEquals("ROOM", risk.get("subcategoryCode").asString());
        assertEquals("HIGH", risk.get("level").asString());
        assertEquals("""
                [{"type":"PRICE_TOO_HIGH","percentAboveAverage":43},{"type":"BANNED_PHONE"}]""",
                risk.get("flags").toString());
        assertEquals("30d", body.get("range").asString());
        assertEquals(Set.of("value", "change"), fieldNames(body.get("activeListings")));
        assertTrue(body.get("activeListings").get("change").isNull());
        assertEquals(Set.of("PENDING_REVIEW", "ACTIVE", "CHANGES_REQUESTED", "REJECTED", "PAUSED"),
                fieldNames(body.get("byStatus")));
        assertEquals(count("listings WHERE status = 'ACTIVE'"), body.get("activeListings").get("value").asInt());
        assertEquals(count("listings WHERE status = 'PAUSED'"), body.get("pausedListings").asInt());
        assertEquals(count("listings WHERE status = 'PENDING_REVIEW'"), body.get("byStatus").get("PENDING_REVIEW").asInt());
        assertTrue(body.get("flaggedPending").asInt() >= 1);
    }

    @Test
    void approveThenPauseAsAGuestSeesIt() throws Exception {
        mockMvc.perform(get("/api/listings/" + id)).andExpect(status().isNotFound());

        mockMvc.perform(admin(moderation(id, APPROVE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.flags").isEmpty())
                .andExpect(jsonPath("$.level").isEmpty())
                .andExpect(jsonPath("$.history[0].action").value("APPROVE"))
                .andExpect(jsonPath("$.history[0].reason").isEmpty());
        mockMvc.perform(get("/api/listings/" + id)).andExpect(status().isOk());

        mockMvc.perform(admin(moderation(id, "{\"action\": \"PAUSE\", \"reason\": \" Wrong price \"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAUSED"))
                .andExpect(jsonPath("$.history[*].reason").value(contains("Wrong price", null)));
        mockMvc.perform(get("/api/listings/" + id)).andExpect(status().isNotFound());
    }

    // The body can't choose the admin
    @Test
    void adminIdIsTheCaller() throws Exception {
        mockMvc.perform(admin(moderation(id, "{\"action\": \"APPROVE\", \"adminId\": 99}")))
                .andExpect(status().isOk());

        assertEquals(3L, jdbcTemplate.queryForObject(
                "SELECT admin_id FROM moderation_logs WHERE listing_id = ?", Long.class, id));
    }

    @Test
    void failedModerationChangesNothing() throws Exception {
        expectError(admin(moderation(id, "{\"action\": \"DELETE\"}")), 400, "ACTION_INVALID");
        expectError(admin(moderation(id, "{}")), 400, "ACTION_INVALID");
        expectError(admin(moderation(id, "{\"action\": \"REJECT\", \"reason\": \"  \"}")), 400, "REASON_REQUIRED");
        expectError(admin(moderation(id, "{\"action\": \"REJECT\", \"reason\": \"" + "a".repeat(501) + "\"}")),
                400, "REASON_TOO_LONG");
        expectError(admin(post(LIST + "/" + id + "/moderation").contentType(MediaType.APPLICATION_JSON)),
                400, "VALIDATION_FAILED");
        expectError(admin(moderation(id, "{\"action\": \"PAUSE\", \"reason\": \"Check\"}")), 409, "STATUS_INVALID");

        assertNothingChanged();
    }

    @Test
    void onlyAdminsCanUseIt() throws Exception {
        for (MockHttpServletRequestBuilder request : allRequests()) {
            expectError(request, 401, "UNAUTHORIZED");
        }
        // A permission in the header does not help without the ADMIN role
        for (String role : List.of("TENANT", "OWNER")) {
            for (MockHttpServletRequestBuilder request : allRequests()) {
                expectError(user(request, role, "LISTINGS_VIEW,LISTINGS_MODERATE"), 403, "FORBIDDEN");
            }
        }
        assertNothingChanged();
    }

    @Test
    void adminNeedsThePermission() throws Exception {
        for (MockHttpServletRequestBuilder request : allRequests()) {
            expectError(user(request, "ADMIN", "USERS_VIEW"), 403, "FORBIDDEN");
        }
        for (String path : List.of(LIST, LIST + "/" + id, LIST + "/stats")) {
            mockMvc.perform(user(get(path), "ADMIN", "LISTINGS_VIEW")).andExpect(status().isOk());
            expectError(user(get(path), "ADMIN", "LISTINGS_MODERATE"), 403, "FORBIDDEN");
        }
        expectError(user(moderation(id, REJECT), "ADMIN", "LISTINGS_VIEW"), 403, "FORBIDDEN");
        assertNothingChanged();
    }

    private List<MockHttpServletRequestBuilder> allRequests() {
        return List.of(get(LIST), get(LIST + "/" + id), get(LIST + "/stats"), moderation(id, REJECT));
    }

    private static MockHttpServletRequestBuilder moderation(long listingId, String body) {
        return post(LIST + "/" + listingId + "/moderation").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder request) {
        return user(request, "ADMIN", "LISTINGS_VIEW,LISTINGS_MODERATE");
    }

    private static MockHttpServletRequestBuilder user(MockHttpServletRequestBuilder request, String role,
                                                      String permissions) {
        return request
                .header("X-User-Id", "3")
                .header("X-User-Role", role)
                .header("X-User-Permissions", permissions);
    }

    private void expectError(MockHttpServletRequestBuilder request, int status, String code) throws Exception {
        mockMvc.perform(request)
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.code").value(code));
    }

    private void assertNothingChanged() {
        assertEquals(1, count("listings WHERE status = 'PENDING_REVIEW' AND id = " + id));
        assertEquals(2, count("listing_flags WHERE NOT resolved AND listing_id = " + id));
        assertEquals(0, count("moderation_logs WHERE listing_id = " + id));
    }

    private int count(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private JsonNode read(MockHttpServletRequestBuilder request) throws Exception {
        String body = mockMvc.perform(admin(request))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(body.contains("\"detail\""));
        return new ObjectMapper().readTree(body);
    }

    private static Set<String> fieldNames(JsonNode node) {
        return node.properties().stream().map(Map.Entry::getKey).collect(Collectors.toSet());
    }
}
