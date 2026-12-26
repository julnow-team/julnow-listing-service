package com.julnow.listing.controller;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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

import tools.jackson.databind.ObjectMapper;

// Owner endpoints against the local Postgres. Every test is rolled back
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OwnerListingControllerTest {

    // Not used by the demo data, so "my listings" has only the rows of the test
    private static final long OWNER = 990001;
    private static final long OTHER_OWNER = 990002;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuthClient authClient;

    @BeforeEach
    void hideExisting() {
        when(authClient.getPlan(anyLong()))
                .thenAnswer(call -> new OwnerPlan(call.getArgument(0), "ACTIVE", 100));
        TestListings.hideExisting(jdbcTemplate);
    }

    @Test
    void createSavesAPendingListingWithAllFields() throws Exception {
        create(room())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.category").value("RENTAL"))
                .andExpect(jsonPath("$.subcategory").value("ROOM"))
                .andExpect(jsonPath("$.price").value(250.0))
                .andExpect(jsonPath("$.priceUnit").value("MONTH"))
                .andExpect(jsonPath("$.discountType").value("NONE"))
                .andExpect(jsonPath("$.availability").value("AVAILABLE"))
                .andExpect(jsonPath("$.contact.phone").value("012345678"))
                .andExpect(jsonPath("$.property.bedrooms").value(1))
                .andExpect(jsonPath("$.property.furnished").value("FULL"))
                .andExpect(jsonPath("$.vehicle").isEmpty())
                .andExpect(jsonPath("$.photos").isEmpty())
                .andExpect(jsonPath("$.moderation").isEmpty());

        assertEquals(OWNER, jdbcTemplate.queryForObject(
                "SELECT owner_id FROM listings WHERE title = 'My room'", Long.class));
    }

    @Test
    void createStayAndTravel() throws Exception {
        Map<String, Object> hotel = room();
        hotel.put("subcategory", "HOTEL");
        create(hotel)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value("STAY"))
                .andExpect(jsonPath("$.priceUnit").value("NIGHT"))
                .andExpect(jsonPath("$.property.bedrooms").value(1));

        create(car())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value("TRAVEL"))
                .andExpect(jsonPath("$.priceUnit").value("DAY"))
                .andExpect(jsonPath("$.vehicle.make").value("Toyota"))
                .andExpect(jsonPath("$.property").isEmpty());
    }

    // The owner can't choose these
    @Test
    void createIgnoresStatusOwnerAndRating() throws Exception {
        Map<String, Object> body = room();
        body.put("status", "ACTIVE");
        body.put("ownerId", OTHER_OWNER);
        body.put("ratingAvg", 5);
        body.put("ratingCount", 100);
        body.put("isFeatured", true);
        body.put("featured", true);
        body.put("moderation", Map.of("action", "APPROVE"));

        create(body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.ratingCount").value(0))
                .andExpect(jsonPath("$.moderation").isEmpty());

        Map<String, Object> row = jdbcTemplate.queryForMap("SELECT * FROM listings WHERE title = 'My room'");
        assertEquals(OWNER, row.get("owner_id"));
        assertEquals("PENDING_REVIEW", row.get("status"));
        assertEquals(false, row.get("is_featured"));
    }

    @Test
    void noDiscountIsSavedAsZero() throws Exception {
        Map<String, Object> body = room();
        body.put("discountType", "NONE");
        body.put("discountValue", -5);

        create(body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.discountValue").value(0.0))
                .andExpect(jsonPath("$.feeType").value("NONE"));
    }

    @Test
    void longGpsValuesAreRounded() throws Exception {
        Map<String, Object> body = room();
        body.put("latitude", 11.549912345678901);
        body.put("longitude", 104.928212345678901);

        create(body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.latitude").value(11.549912))
                .andExpect(jsonPath("$.longitude").value(104.928212));
    }

    // A zero with a huge exponent is still a normal zero
    @Test
    void zeroWithAHugeExponentIsSavedAsZero() throws Exception {
        Map<String, Object> body = room();
        body.put("price", "0e2147483647");

        create(body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.price").value(0.0));
    }

    @Test
    void newListingIsNotPublic() throws Exception {
        create(room()).andExpect(status().isCreated());
        long id = jdbcTemplate.queryForObject("SELECT id FROM listings WHERE title = 'My room'", Long.class);

        mockMvc.perform(get("/api/listings")).andExpect(jsonPath("$.items").isEmpty());
        mockMvc.perform(get("/api/listings/" + id)).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            subcategory, NOPE
            subcategory, ' '
            title, ' '
            description, ' '
            province, ' '
            price, -1
            price, 1.234
            price, 10000000000
            priceUnit, WEEK
            discountType, HALF
            maxGuests, 0
            maxGuests, 40000
            latitude, 91
            longitude, -181
            availability, SOLD
            price, 1e2147483647
            """)
    void badValueGives400(String field, String value) throws Exception {
        Map<String, Object> body = room();
        body.put(field, value);

        create(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @ParameterizedTest
    @CsvSource({"subcategory, 31", "title, 151", "description, 5001", "province, 51", "area, 101", "address, 256"})
    void tooLongTextGives400(String field, int length) throws Exception {
        Map<String, Object> body = room();
        body.put(field, "a".repeat(length));

        create(body).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "\"contact\": {\"email\": \"not-an-email\"}",
            "\"contact\": {\"phone\": \"0123456789012345678901234567890123456789012345678901234567890\"}",
            "\"property\": {\"bedrooms\": -1}",
            "\"property\": {\"sizeM2\": 0}",
            "\"property\": {\"sizeM2\": 1000000}",
            "\"property\": {\"floor\": \"the twenty first floor\"}",
            "\"property\": {\"furnished\": \"SOME\"}",
            "\"discountType\": \"PERCENT\", \"discountValue\": 101",
            "\"discountType\": \"AMOUNT\", \"discountValue\": -5",
            "\"feeType\": \"AMOUNT\", \"feeValue\": 10000000000",
            "\"feeType\": \"PERCENT\", \"feeValue\": 101",
            "\"latitude\": 11.5",
            // Numbers so big or so small that the database can't take them
            "\"latitude\": 1e-20000, \"longitude\": 104.9",
            "\"latitude\": 11.5, \"longitude\": 1e-20000",
            "\"discountType\": \"AMOUNT\", \"discountValue\": 1e2147483647",
            "\"feeType\": \"AMOUNT\", \"feeValue\": 1e2147483647",
            "\"property\": {\"sizeM2\": 1e2147483647}",
            "\"maxGuests\": 1e2147483647",
            "\"property\": {\"bedrooms\": 1e2147483647}"
    })
    void badCombinationGives400(String fields) throws Exception {
        String body = """
                {"subcategory": "ROOM", "title": "Bad", "description": "Text", "price": 10,
                 "province": "Phnom Penh", %s}""".formatted(fields);

        send(post("/api/listings"), OWNER, "OWNER", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void wrongDetailsForTheCategoryGive400() throws Exception {
        Map<String, Object> roomWithVehicle = room();
        roomWithVehicle.put("vehicle", Map.of("make", "Honda"));
        create(roomWithVehicle).andExpect(status().isBadRequest());

        Map<String, Object> carWithProperty = car();
        carWithProperty.put("property", Map.of("bedrooms", 1));
        create(carWithProperty).andExpect(status().isBadRequest());

        Map<String, Object> oldCar = car();
        oldCar.put("vehicle", Map.of("year", 1800));
        create(oldCar).andExpect(status().isBadRequest());
    }

    @Test
    void switchedOffSubcategoryCanOnlyStay() throws Exception {
        long id = insertOwn("ACTIVE");
        jdbcTemplate.update("UPDATE subcategories SET is_active = FALSE WHERE code = 'ROOM'");

        create(room()).andExpect(status().isBadRequest());
        update(id, OWNER, room()).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ACTIVE", "CHANGES_REQUESTED"})
    void editKeepsStatusOwnerAndRating(String listingStatus) throws Exception {
        long id = insertOwn(listingStatus);
        jdbcTemplate.update("UPDATE listings SET rating_avg = 4.5, rating_count = 8 WHERE id = ?", id);
        TestListings.addPhoto(jdbcTemplate, id, "https://img.test/a.jpg", 0);
        Map<String, Object> body = room();
        body.put("title", "Better title");
        body.put("status", "PAUSED");
        body.put("ownerId", OTHER_OWNER);
        body.put("ratingAvg", 1);

        update(id, OWNER, body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Better title"))
                .andExpect(jsonPath("$.status").value(listingStatus))
                .andExpect(jsonPath("$.ratingAvg").value(4.5))
                .andExpect(jsonPath("$.ratingCount").value(8))
                .andExpect(jsonPath("$.photos[*].url").value(contains("https://img.test/a.jpg")));

        assertEquals(OWNER, jdbcTemplate.queryForObject(
                "SELECT owner_id FROM listings WHERE id = ?", Long.class, id));
    }

    // PUT replaces the listing, only a missing availability stays
    @Test
    void editReplacesDetailsAndKeepsAvailability() throws Exception {
        long id = insertOwn("ACTIVE");
        Map<String, Object> full = room();
        full.put("availability", "OCCUPIED");
        full.put("area", "BKK1");
        update(id, OWNER, full).andExpect(jsonPath("$.property.bedrooms").value(1));

        Map<String, Object> small = room();
        small.remove("property");
        small.remove("contact");
        update(id, OWNER, small)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availability").value("OCCUPIED"))
                .andExpect(jsonPath("$.area").isEmpty())
                .andExpect(jsonPath("$.contact.phone").isEmpty())
                .andExpect(jsonPath("$.property").isEmpty());
    }

    @Test
    void editCanChangeSubcategoryOnlyInTheSameCategory() throws Exception {
        long id = insertOwn("ACTIVE");
        Map<String, Object> condo = room();
        condo.put("subcategory", "CONDO");
        update(id, OWNER, condo).andExpect(jsonPath("$.subcategory").value("CONDO"));

        update(id, OWNER, car())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING_REVIEW", "REJECTED", "PAUSED"})
    void editInOtherStatusGives409(String listingStatus) throws Exception {
        long id = insertOwn(listingStatus);

        update(id, OWNER, room())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STATUS_INVALID"));

        assertEquals("Own listing", jdbcTemplate.queryForObject(
                "SELECT title FROM listings WHERE id = ?", String.class, id));
    }

    @Test
    void resubmitGoesBackToReview() throws Exception {
        long id = insertOwn("CHANGES_REQUESTED");

        send(post("/api/listings/" + id + "/resubmit"), OWNER, "OWNER", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING_REVIEW", "ACTIVE", "REJECTED", "PAUSED"})
    void resubmitInOtherStatusGives409(String listingStatus) throws Exception {
        long id = insertOwn(listingStatus);

        send(post("/api/listings/" + id + "/resubmit"), OWNER, "OWNER", null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STATUS_INVALID"));

        assertEquals(listingStatus, statusOf(id));
    }

    @Test
    void anotherOwnersListingLooksMissing() throws Exception {
        long id = insertOwn("CHANGES_REQUESTED");
        long missing = id + 1000;

        for (long target : List.of(id, missing)) {
            for (ResultActions result : List.of(
                    send(get("/api/listings/mine/" + target), OTHER_OWNER, "OWNER", null),
                    update(target, OTHER_OWNER, room()),
                    send(post("/api/listings/" + target + "/resubmit"), OTHER_OWNER, "OWNER", null))) {
                result.andExpect(status().isNotFound())
                        .andExpect(jsonPath("$.code").value("LISTING_NOT_FOUND"));
            }
        }
        send(get("/api/listings/mine"), OTHER_OWNER, "OWNER", null).andExpect(jsonPath("$.items").isEmpty());
        assertEquals("CHANGES_REQUESTED", statusOf(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {"TENANT", "ADMIN"})
    void otherRolesGet403(String role) throws Exception {
        long id = insertOwn("CHANGES_REQUESTED");
        String body = objectMapper.writeValueAsString(room());

        for (MockHttpServletRequestBuilder request : ownerRequests(id)) {
            send(request, OWNER, role, body)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        assertEquals("CHANGES_REQUESTED", statusOf(id));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM listings WHERE owner_id = ?", Integer.class, OWNER));
    }

    // The role is checked before the body
    @ParameterizedTest
    @CsvSource({"TENANT, {}", "TENANT, {", "ADMIN, {}", "ADMIN, {"})
    void otherRolesGet403WithABadBody(String role, String body) throws Exception {
        long id = insertOwn("ACTIVE");

        for (MockHttpServletRequestBuilder request : List.of(post("/api/listings"), put("/api/listings/" + id))) {
            send(request, OWNER, role, body)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
    }

    @Test
    void noLoginGets401() throws Exception {
        for (MockHttpServletRequestBuilder request : ownerRequests(insertOwn("ACTIVE"))) {
            mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        }
    }

    @Test
    void mineShowsEveryStatusNewestFirst() throws Exception {
        long old = TestListings.insert(jdbcTemplate, "ROOM", "Old", "REJECTED", 2);
        long fresh = TestListings.insert(jdbcTemplate, "CAR", "New", "ACTIVE", 1);
        TestListings.insert(jdbcTemplate, "ROOM", "Not mine", "ACTIVE", 0);
        jdbcTemplate.update("UPDATE listings SET owner_id = ? WHERE id IN (?, ?)", OWNER, old, fresh);
        TestListings.addPhoto(jdbcTemplate, fresh, "https://img.test/cover.jpg", 0);
        addLog(old, "REQUEST_CHANGES", "First reason", 2);
        addLog(old, "REJECT", "Last reason", 1);

        send(get("/api/listings/mine"), OWNER, "OWNER", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title").value(contains("New", "Old")))
                .andExpect(jsonPath("$.items[0].coverUrl").value("https://img.test/cover.jpg"))
                .andExpect(jsonPath("$.items[0].moderation").isEmpty())
                .andExpect(jsonPath("$.items[1].status").value("REJECTED"))
                .andExpect(jsonPath("$.items[1].moderation.action").value("REJECT"))
                .andExpect(jsonPath("$.items[1].moderation.reason").value("Last reason"))
                .andExpect(jsonPath("$.items[1].moderation.adminId").doesNotExist())
                .andExpect(jsonPath("$.totalItems").value(2));

        send(get("/api/listings/mine?status=REJECTED&size=1"), OWNER, "OWNER", null)
                .andExpect(jsonPath("$.items[*].title").value(contains("Old")))
                .andExpect(jsonPath("$.totalItems").value(1));

        send(get("/api/listings/mine/" + old), OWNER, "OWNER", null)
                .andExpect(jsonPath("$.moderation.reason").value("Last reason"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"status=NOPE", "page=-1", "size=0", "size=51"})
    void badQueryGives400(String query) throws Exception {
        send(get("/api/listings/mine?" + query), OWNER, "OWNER", null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    // Postgres can't save the character 0
    @Test
    void zeroCharacterIsRemoved() throws Exception {
        Map<String, Object> body = room();
        body.put("title", "My\0 room");

        create(body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("My room"));
    }

    private static Map<String, Object> room() {
        Map<String, Object> body = new HashMap<>();
        body.put("subcategory", "ROOM");
        body.put("title", "My room");
        body.put("description", "Quiet room");
        body.put("price", 250);
        body.put("province", "Phnom Penh");
        body.put("contact", Map.of("name", "Dara", "phone", "012345678"));
        body.put("property", Map.of("bedrooms", 1, "furnished", "FULL", "sizeM2", 28));
        return body;
    }

    private static Map<String, Object> car() {
        Map<String, Object> body = room();
        body.put("subcategory", "CAR");
        body.put("title", "My car");
        body.remove("property");
        body.put("vehicle", Map.of("make", "Toyota", "model", "Prius", "year", 2012));
        return body;
    }

    private static List<MockHttpServletRequestBuilder> ownerRequests(long id) {
        return List.of(
                get("/api/listings/mine"),
                get("/api/listings/mine/" + id),
                post("/api/listings"),
                put("/api/listings/" + id),
                post("/api/listings/" + id + "/resubmit"));
    }

    private long insertOwn(String listingStatus) {
        long id = TestListings.insert(jdbcTemplate, "ROOM", "Own listing", listingStatus, 1);
        jdbcTemplate.update("UPDATE listings SET owner_id = ? WHERE id = ?", OWNER, id);
        return id;
    }

    private void addLog(long listingId, String action, String reason, int daysAgo) {
        jdbcTemplate.update("""
                INSERT INTO moderation_logs (listing_id, admin_id, action, reason, created_at)
                VALUES (?, 3, ?, ?, NOW() - make_interval(days => ?))""", listingId, action, reason, daysAgo);
    }

    private String statusOf(long id) {
        return jdbcTemplate.queryForObject("SELECT status FROM listings WHERE id = ?", String.class, id);
    }

    private ResultActions create(Map<String, Object> body) throws Exception {
        return send(post("/api/listings"), OWNER, "OWNER", objectMapper.writeValueAsString(body));
    }

    private ResultActions update(long id, long ownerId, Map<String, Object> body) throws Exception {
        return send(put("/api/listings/" + id), ownerId, "OWNER", objectMapper.writeValueAsString(body));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, long userId, String role, String body)
            throws Exception {
        request.header("X-User-Id", userId).header("X-User-Role", role);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body.getBytes(StandardCharsets.UTF_8));
        }
        return mockMvc.perform(request);
    }
}
