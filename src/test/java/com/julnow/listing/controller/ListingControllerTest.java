package com.julnow.listing.controller;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.listing.TestListings;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// Public listing endpoints against the local Postgres, like a guest. Every test is rolled back
@SpringBootTest
@AutoConfigureMockMvc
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
