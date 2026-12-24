package com.julnow.listing.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.listing.TestListings;
import com.julnow.listing.TestPhotos;
import com.julnow.listing.common.PhotoStorage;

// Which paths a guest can open, and that their neighbours still need login
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PublicPathsTest {

    private List<String> publicPaths;
    private String photoUrl;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PhotoStorage photoStorage;

    // The detail and the photo answer 404 without a real one
    @BeforeEach
    void addListing() {
        long id = TestListings.insert(jdbcTemplate, "ROOM", "Room", "ACTIVE", 1);
        photoUrl = photoStorage.save(TestPhotos.jpeg());
        publicPaths = List.of("/api/categories", "/api/listings", "/api/listings/" + id, photoUrl);
    }

    @AfterEach
    void deletePhoto() {
        photoStorage.delete(photoUrl);
    }

    @Test
    void publicPathsOpenWithoutHeaders() throws Exception {
        for (String path : publicPaths) {
            mockMvc.perform(get(path)).andExpect(status().isOk());
        }
    }

    // Broken headers must not turn a public path into a 401
    @Test
    void publicPathsOpenWithGarbageHeaders() throws Exception {
        for (String path : publicPaths) {
            mockMvc.perform(garbageHeaders(get(path))).andExpect(status().isOk());
        }
    }

    @Test
    void publicPathsOpenWithForgedAdminHeaders() throws Exception {
        for (String path : publicPaths) {
            mockMvc.perform(get(path)
                            .header("X-User-Id", "1")
                            .header("X-User-Role", "ADMIN")
                            .header("X-User-Permissions", "ADMINS_MANAGE"))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void publicPathsOpenWithBadAuthorizationHeader() throws Exception {
        for (String path : publicPaths) {
            mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, "Bearer garbage"))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void healthIsOpen() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void neighboursNeedLogin() throws Exception {
        for (MockHttpServletRequestBuilder request : protectedRequests()) {
            mockMvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        }
    }

    // Fails closed: bad headers or a bad token never give a login
    @Test
    void neighboursNeedLoginWithGarbageHeaders() throws Exception {
        for (MockHttpServletRequestBuilder request : protectedRequests()) {
            mockMvc.perform(garbageHeaders(request).header(HttpHeaders.AUTHORIZATION, "Bearer garbage"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void ownerPathsOpenAfterLogin() throws Exception {
        mockMvc.perform(get("/api/listings/mine").header("X-User-Id", "7").header("X-User-Role", "OWNER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());
    }

    private static List<MockHttpServletRequestBuilder> protectedRequests() {
        return List.of(
                get("/api/listings/mine"),
                get("/api/listings/mine/12"),
                get("/api/listings/abc"),
                get("/api/listings/12/anything"),
                post("/api/listings"),
                put("/api/listings/12"),
                post("/api/listings/12/resubmit"),
                get("/api/listings/photos"),
                get("/api/listings/photos/a/b.jpg"),
                post("/api/listings/photos/a.jpg"),
                delete("/api/listings/photos/a.jpg"),
                get("/api/listings/12/photos"),
                post("/api/listings/12/photos"),
                delete("/api/listings/12/photos/3"),
                put("/api/listings/12/photos/order"),
                get("/api/listings/wishlist"),
                get("/api/listings/wishlist/ids"),
                put("/api/listings/12/wishlist"),
                delete("/api/listings/12/wishlist"),
                post("/api/categories"),
                get("/api/bookings"));
    }

    private static MockHttpServletRequestBuilder garbageHeaders(MockHttpServletRequestBuilder request) {
        return request
                .header("X-User-Id", "-1")
                .header("X-User-Role", " ")
                .header("X-User-Permissions", ",,");
    }
}
