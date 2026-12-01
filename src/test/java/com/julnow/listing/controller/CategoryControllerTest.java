package com.julnow.listing.controller;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// GET /api/categories against the local Postgres with the V2 seed.
// No token and no X-User-* headers, like a request from the gateway on a public path
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CategoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void khmer() throws Exception {
        categories("km")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("ជួល"))
                .andExpect(jsonPath("$[0].subcategories[0].name").value("បន្ទប់"));
    }

    @Test
    void english() throws Exception {
        categories("en")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Rental"))
                .andExpect(jsonPath("$[0].subcategories[0].name").value("Room"));
    }

    @Test
    void fullHeaderFromBrowser() throws Exception {
        categories("km-KH,km;q=0.9,en;q=0.8")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("ជួល"));
    }

    @Test
    void chineseFallsBackToEnglish() throws Exception {
        categories("zh")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Rental"))
                .andExpect(jsonPath("$[0].subcategories[0].name").value("Room"));
    }

    @Test
    void noHeaderGivesEnglish() throws Exception {
        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Rental"));
    }

    @Test
    void authorizationHeaderIsIgnored() throws Exception {
        mockMvc.perform(get("/api/categories").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-token"))
                .andExpect(status().isOk());
    }

    @Test
    void seedInSortOrder() throws Exception {
        categories("en")
                .andExpect(jsonPath("$[*].code").value(contains("RENTAL", "STAY", "TRAVEL")))
                .andExpect(jsonPath("$[0].subcategories[*].code")
                        .value(contains("ROOM", "CONDO", "APARTMENT")));
    }

    // Same fields as docs/api-contract.md "GET /api/categories", no ids
    @Test
    void responseShapeMatchesTheContract() throws Exception {
        String body = categories("km").andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode rental = new ObjectMapper().readTree(body).get(0);
        JsonNode room = rental.get("subcategories").get(0);

        assertEquals(Set.of("code", "name", "imageUrl", "subcategories"), fieldNames(rental));
        assertEquals(Set.of("code", "name", "defaultPriceUnit"), fieldNames(room));
        assertEquals("RENTAL", rental.get("code").asString());
        assertTrue(rental.get("imageUrl").isNull());
        assertEquals("ROOM", room.get("code").asString());
        assertEquals("MONTH", room.get("defaultPriceUnit").asString());
    }

    private ResultActions categories(String acceptLanguage) throws Exception {
        return mockMvc.perform(get("/api/categories").header(HttpHeaders.ACCEPT_LANGUAGE, acceptLanguage));
    }

    private static Set<String> fieldNames(JsonNode node) {
        return node.properties().stream().map(Map.Entry::getKey).collect(Collectors.toSet());
    }
}
