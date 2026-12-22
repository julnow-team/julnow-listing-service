package com.julnow.listing.controller;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.listing.TestListings;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// Public listing endpoints against the local Postgres, like a guest. Every test is rolled back
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ListingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void hideExisting() {
        TestListings.hideExisting(jdbcTemplate);
    }

    @Test
    void listWithDefaults() throws Exception {
        TestListings.insert(jdbcTemplate, "ROOM", "Old room", "ACTIVE", 2);
        TestListings.insert(jdbcTemplate, "CAR", "New car", "ACTIVE", 1);
        TestListings.insert(jdbcTemplate, "ROOM", "Hidden", "PENDING_REVIEW", 0);

        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title").value(contains("New car", "Old room")))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void listWithFilters() throws Exception {
        TestListings.insert(jdbcTemplate, "ROOM", "Studio one", "ACTIVE", 1);
        TestListings.insert(jdbcTemplate, "ROOM", "Studio two", "ACTIVE", 2);
        TestListings.insert(jdbcTemplate, "CONDO", "Studio three", "ACTIVE", 3);

        mockMvc.perform(get("/api/listings?category=RENTAL&subcategory=ROOM&q=studio&page=1&size=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].title").value(contains("Studio two")))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    // Same fields as docs/api-contract.md "Public listings". No status, owner or contact
    @Test
    void listShapeMatchesTheContract() throws Exception {
        TestListings.insert(jdbcTemplate, "ROOM", "Room", "ACTIVE", 1);

        JsonNode body = read("/api/listings");

        assertEquals(Set.of("items", "page", "size", "totalItems", "totalPages"), fieldNames(body));
        assertEquals(Set.of("id", "title", "category", "subcategory", "price", "priceUnit", "discountType",
                        "discountValue", "province", "area", "availability", "coverUrl", "ratingAvg", "ratingCount",
                        "createdAt"),
                fieldNames(body.get("items").get(0)));
    }

    @Test
    void wrongParametersAre400() throws Exception {
        for (String query : List.of("page=-1", "size=0", "size=51", "page=abc", "q=" + "a".repeat(101))) {
            mockMvc.perform(get("/api/listings?" + query))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    void zeroCharacterInAFilterIsNotAnError() throws Exception {
        mockMvc.perform(get("/api/listings").param("q", "room\0").param("category", "\0"))
                .andExpect(status().isOk());
    }

    @Test
    void detail() throws Exception {
        long id = TestListings.insert(jdbcTemplate, "ROOM", "Room", "ACTIVE", 1);
        TestListings.addPhoto(jdbcTemplate, id, "https://img.test/1.jpg", 0);
        jdbcTemplate.update("INSERT INTO property_details (listing_id, bedrooms) VALUES (?, 1)", id);

        JsonNode body = read("/api/listings/" + id);

        assertEquals("Room", body.get("title").asString());
        assertEquals("https://img.test/1.jpg", body.get("photos").get(0).get("url").asString());
        assertEquals(1, body.get("property").get("bedrooms").asInt());
        assertTrue(body.get("vehicle").isNull());
    }

    // The test listing has a phone number, it must not be in the answer
    @Test
    void detailShapeMatchesTheContract() throws Exception {
        long id = TestListings.insert(jdbcTemplate, "ROOM", "Room", "ACTIVE", 1);
        TestListings.addPhoto(jdbcTemplate, id, "https://img.test/1.jpg", 0);
        jdbcTemplate.update("INSERT INTO property_details (listing_id, bedrooms) VALUES (?, 1)", id);
        jdbcTemplate.update("INSERT INTO vehicle_details (listing_id, make) VALUES (?, 'Honda')", id);

        JsonNode body = read("/api/listings/" + id);

        assertEquals(Set.of("id", "title", "description", "category", "subcategory", "price", "priceUnit",
                        "discountType", "discountValue", "feeType", "feeValue", "maxGuests", "province", "area",
                        "address", "latitude", "longitude", "availability", "ratingAvg", "ratingCount", "photos",
                        "property", "vehicle", "createdAt"),
                fieldNames(body));
        assertEquals(Set.of("url", "sortOrder"), fieldNames(body.get("photos").get(0)));
        assertEquals(Set.of("bedrooms", "bathrooms", "sizeM2", "floor", "facing", "furnished", "buildingAgeYears",
                "petFriendly", "bedType"), fieldNames(body.get("property")));
        assertEquals(Set.of("make", "model", "year", "spec"), fieldNames(body.get("vehicle")));
        assertFalse(body.toString().contains("012345678"));
    }

    // Same answer for a hidden listing and a missing one, also for the owner
    @Test
    void notActiveAndMissingAreTheSame404() throws Exception {
        List<Long> ids = List.of(
                TestListings.insert(jdbcTemplate, "ROOM", "Room", "PENDING_REVIEW", 1),
                TestListings.insert(jdbcTemplate, "ROOM", "Room", "CHANGES_REQUESTED", 1),
                TestListings.insert(jdbcTemplate, "ROOM", "Room", "REJECTED", 1),
                TestListings.insert(jdbcTemplate, "ROOM", "Room", "PAUSED", 1),
                0L);
        for (Long id : ids) {
            mockMvc.perform(get("/api/listings/" + id).header("X-User-Id", "7").header("X-User-Role", "OWNER"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("LISTING_NOT_FOUND"))
                    .andExpect(jsonPath("$.detail").value("Listing not found"));
        }
    }

    @Test
    void tooBigIdIs400() throws Exception {
        mockMvc.perform(get("/api/listings/99999999999999999999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    private JsonNode read(String path) throws Exception {
        String body = mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return new ObjectMapper().readTree(body);
    }

    private static Set<String> fieldNames(JsonNode node) {
        return node.properties().stream().map(Map.Entry::getKey).collect(Collectors.toSet());
    }
}
