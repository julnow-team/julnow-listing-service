package com.julnow.listing.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.listing.TestListings;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// GET /internal/listings/{id} against the local Postgres. Every test is rolled back
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class InternalListingControllerTest {

    private static final String SECRET_HEADER = "X-Internal-Secret";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${julnow.internal.secret}")
    private String secret;

    private String path;

    @BeforeEach
    void addListing() {
        long id = TestListings.insert(jdbcTemplate, "ROOM", "Room", "ACTIVE", 1);
        jdbcTemplate.update("""
                UPDATE listings SET fee_type = 'PERCENT', fee_value = 5, discount_type = 'AMOUNT', discount_value = 10.5,
                                    max_guests = 2
                WHERE id = ?""", id);
        path = "/internal/listings/" + id;
    }

    @Test
    void rightSecretGivesTheStoredValues() throws Exception {
        mockMvc.perform(get(path).header(SECRET_HEADER, secret))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Room"))
                .andExpect(jsonPath("$.category").value("RENTAL"))
                .andExpect(jsonPath("$.ownerId").value(7))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.availability").value("AVAILABLE"))
                .andExpect(jsonPath("$.price").value(250.0))
                .andExpect(jsonPath("$.priceUnit").value("MONTH"))
                .andExpect(jsonPath("$.discountType").value("AMOUNT"))
                .andExpect(jsonPath("$.discountValue").value(10.5))
                .andExpect(jsonPath("$.feeType").value("PERCENT"))
                .andExpect(jsonPath("$.feeValue").value(5.0))
                .andExpect(jsonPath("$.maxGuests").value(2));
    }

    // Same fields as docs/api-contract.md "Internal endpoints", no contact
    @Test
    void shapeMatchesTheContract() throws Exception {
        String body = mockMvc.perform(get(path).header(SECRET_HEADER, secret))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode listing = new ObjectMapper().readTree(body);

        assertEquals(Set.of("id", "title", "category", "ownerId", "status", "availability", "price", "priceUnit",
                        "discountType", "discountValue", "feeType", "feeValue", "maxGuests"),
                listing.properties().stream().map(Map.Entry::getKey).collect(Collectors.toSet()));
    }

    // The secret is checked first, so a caller without it can't find out the status
    @Test
    void notActiveIs409() throws Exception {
        for (String status : List.of("PENDING_REVIEW", "CHANGES_REQUESTED", "REJECTED", "PAUSED")) {
            long id = TestListings.insert(jdbcTemplate, "ROOM", "Room", status, 1);

            mockMvc.perform(get("/internal/listings/" + id).header(SECRET_HEADER, secret))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("LISTING_NOT_AVAILABLE"))
                    .andExpect(jsonPath("$.price").doesNotExist());
            mockMvc.perform(get("/internal/listings/" + id)).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void missingListingIs404() throws Exception {
        mockMvc.perform(get("/internal/listings/0").header(SECRET_HEADER, secret))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("LISTING_NOT_FOUND"));
    }

    @Test
    void noSecretOrWrongSecretIs401() throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        for (String wrong : List.of("", " ", "wrong", secret + "x", secret.substring(1), secret.toUpperCase())) {
            mockMvc.perform(get(path).header(SECRET_HEADER, wrong))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        }
    }

    @Test
    void userHeadersDoNotOpenIt() throws Exception {
        for (String role : List.of("ADMIN", "OWNER", "INTERNAL")) {
            mockMvc.perform(get(path).header("X-User-Id", "7").header("X-User-Role", role))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void unknownInternalPathNeedsTheSecretToo() throws Exception {
        mockMvc.perform(get("/internal/anything")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/internal/anything").header(SECRET_HEADER, secret)).andExpect(status().isNotFound());
    }

    @Test
    void secretDoesNotOpenOtherPaths() throws Exception {
        mockMvc.perform(post("/api/listings").header(SECRET_HEADER, secret)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/listings").header(SECRET_HEADER, secret)).andExpect(status().isUnauthorized());
    }
}
