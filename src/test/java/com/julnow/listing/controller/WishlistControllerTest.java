package com.julnow.listing.controller;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.listing.TestListings;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// Wishlist endpoints against the local Postgres. Every test is rolled back
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class WishlistControllerTest {

    private static final long USER = 990001;
    private static final long OTHER_USER = 990002;
    // TestListings.insert uses owner 7
    private static final long OWNER = 7;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private SqlSessionTemplate sqlSession;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void saveTwiceIsOneRow() throws Exception {
        long id = insert("ROOM", "Room", "ACTIVE");

        for (int i = 0; i < 2; i++) {
            mockMvc.perform(as(USER, "TENANT", put(path(id))))
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));
        }

        assertEquals(1, rows(USER, id));
    }

    @Test
    void removeTwiceAndUnknownIdAre204() throws Exception {
        long id = insert("ROOM", "Room", "ACTIVE");
        save(USER, id);

        for (long listingId : List.of(id, id, 0L)) {
            mockMvc.perform(as(USER, "TENANT", delete(path(listingId))))
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));
        }

        assertEquals(0, rows(USER, id));
    }

    // Also for the owner of the listing
    @Test
    void saveNotActiveOrMissingIsTheSame404() throws Exception {
        List<Long> ids = List.of(
                insert("ROOM", "Room", "PENDING_REVIEW"),
                insert("ROOM", "Room", "CHANGES_REQUESTED"),
                insert("ROOM", "Room", "REJECTED"),
                insert("ROOM", "Room", "PAUSED"),
                0L);
        for (Long id : ids) {
            mockMvc.perform(as(OWNER, "OWNER", put(path(id))))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("LISTING_NOT_FOUND"))
                    .andExpect(jsonPath("$.detail").value("Listing not found"));
            assertEquals(0, rows(OWNER, id));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING_REVIEW", "CHANGES_REQUESTED", "REJECTED", "PAUSED"})
    void notActiveIsHiddenAndComesBack(String status) throws Exception {
        long stays = insert("ROOM", "Stays", "ACTIVE");
        long hidden = insert("ROOM", "Hidden", "ACTIVE");
        save(USER, stays);
        save(USER, hidden);

        setStatus(hidden, status);
        expectSaved(USER, stays);

        setStatus(hidden, "ACTIVE");
        expectSaved(USER, hidden, stays);
    }

    @Test
    void removeWorksWhenNotActive() throws Exception {
        long id = insert("ROOM", "Room", "ACTIVE");
        save(USER, id);
        setStatus(id, "PAUSED");

        mockMvc.perform(as(USER, "TENANT", delete(path(id)))).andExpect(status().isNoContent());

        assertEquals(0, rows(USER, id));
    }

    @Test
    void occupiedStaysInTheList() throws Exception {
        long id = insert("ROOM", "Room", "ACTIVE");
        save(USER, id);
        jdbcTemplate.update("UPDATE listings SET availability = 'OCCUPIED' WHERE id = ?", id);

        mockMvc.perform(as(USER, "TENANT", get("/api/listings/wishlist")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].availability").value("OCCUPIED"));
    }

    @Test
    void usersDoNotSeeOrRemoveEachOthersSaves() throws Exception {
        long mine = insert("ROOM", "Mine", "ACTIVE");
        long both = insert("ROOM", "Both", "ACTIVE");
        save(USER, mine);
        save(USER, both);
        save(OTHER_USER, both);

        expectSaved(OTHER_USER, both);

        mockMvc.perform(as(OTHER_USER, "TENANT", delete(path(mine)))).andExpect(status().isNoContent());
        mockMvc.perform(as(OTHER_USER, "TENANT", delete(path(both)))).andExpect(status().isNoContent());

        expectSaved(OTHER_USER);
        expectSaved(USER, both, mine);
    }

    // A user id in the request is ignored
    @Test
    void userComesOnlyFromTheHeaders() throws Exception {
        long id = insert("ROOM", "Room", "ACTIVE");

        mockMvc.perform(as(USER, "TENANT", put(path(id)).param("userId", String.valueOf(OTHER_USER))))
                .andExpect(status().isNoContent());

        assertEquals(1, rows(USER, id));
        assertEquals(0, rows(OTHER_USER, id));
    }

    @Test
    void categoryAndPages() throws Exception {
        long room = insert("ROOM", "Room", "ACTIVE");
        long condo = insert("CONDO", "Condo", "ACTIVE");
        long car = insert("CAR", "Car", "ACTIVE");
        for (long id : List.of(room, condo, car)) {
            save(USER, id);
        }

        mockMvc.perform(as(USER, "TENANT", get("/api/listings/wishlist?category=RENTAL&page=1&size=1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title").value(contains("Room")))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));
        mockMvc.perform(as(USER, "TENANT", get("/api/listings/wishlist?category=UNKNOWN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalItems").value(0));
        mockMvc.perform(as(USER, "TENANT", get("/api/listings/wishlist?category=")))
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.size").value(10));
    }

    @Test
    void itemIsTheSameAsInThePublicList() throws Exception {
        TestListings.hideExisting(jdbcTemplate);
        long id = insert("ROOM", "Room", "ACTIVE");
        TestListings.addPhoto(jdbcTemplate, id, "https://img.test/1.jpg", 0);
        save(USER, id);

        JsonNode saved = read(as(USER, "TENANT", get("/api/listings/wishlist")));
        JsonNode listed = read(get("/api/listings"));

        assertEquals("https://img.test/1.jpg", saved.get("items").get(0).get("coverUrl").asString());
        assertEquals(listed, saved);
    }

    @Test
    void nothingSavedIsAnEmptyList() throws Exception {
        expectSaved(USER);
    }

    @ParameterizedTest
    @ValueSource(strings = {"TENANT", "OWNER"})
    void tenantAndOwnerAreAllowed(String role) throws Exception {
        long id = insert("ROOM", "Room", "ACTIVE");

        // Owner 7 saves an own listing here
        mockMvc.perform(as(OWNER, role, put(path(id)))).andExpect(status().isNoContent());
        mockMvc.perform(as(OWNER, role, get("/api/listings/wishlist"))).andExpect(status().isOk());
        mockMvc.perform(as(OWNER, role, get("/api/listings/wishlist/ids"))).andExpect(status().isOk());
        mockMvc.perform(as(OWNER, role, delete(path(id)))).andExpect(status().isNoContent());
    }

    // The bad values show that the role is checked before the 400
    @Test
    void adminIs403() throws Exception {
        for (MockHttpServletRequestBuilder request : requests()) {
            mockMvc.perform(as(USER, "ADMIN", request))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
    }

    @Test
    void noLoginIs401() throws Exception {
        for (MockHttpServletRequestBuilder request : requests()) {
            mockMvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        }
    }

    @Test
    void wrongValuesAre400() throws Exception {
        for (MockHttpServletRequestBuilder request : List.of(
                get("/api/listings/wishlist?page=-1"),
                get("/api/listings/wishlist?page=abc"),
                get("/api/listings/wishlist?size=0"),
                get("/api/listings/wishlist?size=51"),
                put("/api/listings/99999999999999999999/wishlist"),
                delete("/api/listings/99999999999999999999/wishlist"))) {
            mockMvc.perform(as(USER, "TENANT", request))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    void anIdThatIsNotANumberIs404() throws Exception {
        for (MockHttpServletRequestBuilder request : List.of(
                put("/api/listings/abc/wishlist"),
                delete("/api/listings/abc/wishlist"))) {
            mockMvc.perform(as(USER, "TENANT", request))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        }
    }

    @Test
    void publicListAndDetailStayOpen() throws Exception {
        long id = insert("ROOM", "Room", "ACTIVE");

        mockMvc.perform(get("/api/listings")).andExpect(status().isOk());
        mockMvc.perform(get("/api/listings/" + id)).andExpect(status().isOk());
    }

    private static List<MockHttpServletRequestBuilder> requests() {
        return List.of(
                put(path(12)),
                delete(path(12)),
                get("/api/listings/wishlist"),
                get("/api/listings/wishlist/ids"),
                put("/api/listings/99999999999999999999/wishlist"),
                delete("/api/listings/99999999999999999999/wishlist"),
                get("/api/listings/wishlist?size=0"));
    }

    // List, total and ids must agree
    private void expectSaved(long userId, Long... ids) throws Exception {
        List<Long> expected = List.of(ids);
        JsonNode list = read(as(userId, "TENANT", get("/api/listings/wishlist")));
        JsonNode saved = read(as(userId, "TENANT", get("/api/listings/wishlist/ids")));

        assertEquals(expected, list.get("items").valueStream().map(item -> item.get("id").asLong()).toList());
        assertEquals(expected.size(), list.get("totalItems").asInt());
        assertEquals(expected, saved.get("listingIds").valueStream().map(JsonNode::asLong).toList());
    }

    private void save(long userId, long listingId) throws Exception {
        mockMvc.perform(as(userId, "TENANT", put(path(listingId)))).andExpect(status().isNoContent());
    }

    // The test is one transaction, so MyBatis would answer the next read from its cache
    private void setStatus(long id, String status) {
        jdbcTemplate.update("""
                UPDATE listings SET status = ?, pause_reason = CASE WHEN ? = 'PAUSED' THEN 'ADMIN' END
                WHERE id = ?""", status, status, id);
        sqlSession.clearCache();
    }

    private long insert(String subcategory, String title, String status) {
        return TestListings.insert(jdbcTemplate, subcategory, title, status, 0);
    }

    private int rows(long userId, long listingId) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM wishlists WHERE user_id = ? AND listing_id = ?",
                Integer.class, userId, listingId);
    }

    private JsonNode read(MockHttpServletRequestBuilder request) throws Exception {
        String body = mockMvc.perform(request)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(body);
    }

    private static String path(long listingId) {
        return "/api/listings/" + listingId + "/wishlist";
    }

    private static MockHttpServletRequestBuilder as(long userId, String role, MockHttpServletRequestBuilder request) {
        return request.header("X-User-Id", String.valueOf(userId)).header("X-User-Role", role);
    }
}
