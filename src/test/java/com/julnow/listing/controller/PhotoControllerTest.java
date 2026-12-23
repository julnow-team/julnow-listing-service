package com.julnow.listing.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.listing.TestListings;
import com.julnow.listing.TestPhotos;

// Photo endpoints against the local Postgres. Every test is rolled back, that also removes the files
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PhotoControllerTest {

    // TestListings.insert uses owner 7
    private static final long OWNER = 7;
    private static final long OTHER_OWNER = 990002;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${julnow.photos.dir}")
    private String folder;

    @Test
    void uploadAddsThePhotoAtTheEnd() throws Exception {
        long id = insert("ACTIVE");
        TestListings.addPhoto(jdbcTemplate, id, "https://img.test/old.jpg", 0);

        upload(id, TestPhotos.jpeg())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[*].sortOrder").value(contains(0, 1)))
                .andExpect(jsonPath("$[0].url").value("https://img.test/old.jpg"))
                .andExpect(jsonPath("$[1].id").isNumber())
                .andExpect(jsonPath("$[1].url").value(startsWith("/api/listings/photos/")))
                .andExpect(jsonPath("$[1].contentHash").doesNotExist());
    }

    @Test
    void savedPhotoIsPublicAndHasNoGps() throws Exception {
        long id = insert("PENDING_REVIEW");
        upload(id, TestPhotos.withExif(TestPhotos.jpeg(), 6, ByteOrder.BIG_ENDIAN)).andExpect(status().isCreated());

        byte[] photo = mockMvc.perform(get(urlOf(id)).accept("image/*"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andExpect(header().stringValues("X-Content-Type-Options", "nosniff"))
                .andExpect(header().stringValues("Cache-Control", "max-age=86400, public"))
                .andReturn().getResponse().getContentAsByteArray();

        assertEquals(40, TestPhotos.decode(photo).getWidth());
        assertFalse(TestPhotos.contains(photo, TestPhotos.GPS_TEXT));
        // The admin page compares this hash to find duplicate photos
        assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(photo)),
                jdbcTemplate.queryForObject("SELECT content_hash FROM listing_photos WHERE listing_id = ?",
                        String.class, id));
    }

    @Test
    void firstPhotoIsTheCoverInListAndDetail() throws Exception {
        TestListings.hideExisting(jdbcTemplate);
        long id = insert("ACTIVE");
        upload(id, TestPhotos.jpeg()).andExpect(status().isCreated());
        String url = urlOf(id);

        mockMvc.perform(get("/api/listings")).andExpect(jsonPath("$.items[0].coverUrl").value(url));
        mockMvc.perform(get("/api/listings/" + id))
                .andExpect(jsonPath("$.photos[0].url").value(url))
                .andExpect(jsonPath("$.photos[0].id").doesNotExist());
        send(get("/api/listings/mine/" + id), OWNER, "OWNER")
                .andExpect(jsonPath("$.photos[0].url").value(url))
                .andExpect(jsonPath("$.photos[0].id").value(photoIds(id).getFirst()));
    }

    @Test
    void eleventhPhotoGives409() throws Exception {
        long id = insertWithPhotos("ACTIVE", 10);

        upload(id, TestPhotos.jpeg())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PHOTO_LIMIT"));
        assertEquals(10, photoIds(id).size());
    }

    @Test
    void deleteClosesTheGap() throws Exception {
        long id = insertWithPhotos("ACTIVE", 4);
        List<Long> ids = photoIds(id);

        send(delete(photosOf(id) + "/" + ids.get(0)), OWNER, "OWNER")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].url").value(contains("photo-1", "photo-2", "photo-3")))
                .andExpect(jsonPath("$[*].sortOrder").value(contains(0, 1, 2)));

        send(delete(photosOf(id) + "/" + ids.get(2)), OWNER, "OWNER")
                .andExpect(jsonPath("$[*].url").value(contains("photo-1", "photo-3")))
                .andExpect(jsonPath("$[*].sortOrder").value(contains(0, 1)));
    }

    @Test
    void lastPhotoCanBeDeleted() throws Exception {
        long id = insertWithPhotos("CHANGES_REQUESTED", 1);

        send(delete(photosOf(id) + "/" + photoIds(id).getFirst()), OWNER, "OWNER")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(hasSize(0)));
    }

    // The photo is there, but on another listing of the same owner
    @Test
    void deletePhotoOfAnotherListingGives404() throws Exception {
        long id = insertWithPhotos("ACTIVE", 1);
        long other = insertWithPhotos("ACTIVE", 1);

        send(delete(photosOf(id) + "/" + photoIds(other).getFirst()), OWNER, "OWNER")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PHOTO_NOT_FOUND"));
        assertEquals(1, photoIds(other).size());
    }

    @Test
    void reorderKeepsIdsAndChangesTheCover() throws Exception {
        long id = insertWithPhotos("ACTIVE", 3);
        List<Long> ids = photoIds(id);

        reorder(id, "[%d, %d, %d]".formatted(ids.get(2), ids.get(0), ids.get(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].url").value(contains("photo-2", "photo-0", "photo-1")))
                .andExpect(jsonPath("$[*].sortOrder").value(contains(0, 1, 2)));
        assertEquals(List.of(ids.get(2), ids.get(0), ids.get(1)), photoIds(id));
    }

    @Test
    void reorderNeedsEveryPhotoOnce() throws Exception {
        long id = insertWithPhotos("ACTIVE", 2);
        long other = insertWithPhotos("ACTIVE", 1);
        long first = photoIds(id).get(0);
        long second = photoIds(id).get(1);
        long foreign = photoIds(other).getFirst();

        for (String ids : List.of("[]", "[" + first + "]", "[%d, %d]".formatted(first, first),
                "[%d, %d]".formatted(first, foreign), "[%d, %d, %d]".formatted(first, second, foreign),
                "[%d, %d, %d]".formatted(first, second, second), "[%d, null]".formatted(first), "null", "\"x\"")) {
            reorder(id, ids)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
        assertEquals(List.of(first, second), photoIds(id));
        assertEquals(1, photoIds(other).size());
    }

    @Test
    void emptyListingCanBeReordered() throws Exception {
        reorder(insert("ACTIVE"), "[]").andExpect(status().isOk()).andExpect(jsonPath("$").value(hasSize(0)));
    }

    @ParameterizedTest
    @CsvSource({"PENDING_REVIEW, true", "CHANGES_REQUESTED, true", "ACTIVE, true", "REJECTED, false", "PAUSED, false"})
    void statusDecidesIfPhotosCanChange(String listingStatus, boolean allowed) throws Exception {
        long id = insertWithPhotos(listingStatus, 1);
        long photoId = photoIds(id).getFirst();

        List<ResultActions> results = List.of(
                upload(id, TestPhotos.jpeg()),
                reorder(id, allowed ? photoIds(id).toString() : "[" + photoId + "]"),
                send(delete(photosOf(id) + "/" + photoId), OWNER, "OWNER"));
        for (ResultActions result : results) {
            if (allowed) {
                result.andExpect(status().is2xxSuccessful());
            } else {
                result.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("STATUS_INVALID"));
            }
        }
        assertEquals(1, photoIds(id).size());
        assertEquals(listingStatus, jdbcTemplate.queryForObject(
                "SELECT status FROM listings WHERE id = ?", String.class, id));
    }

    @Test
    void anotherOwnersListingLooksMissing() throws Exception {
        long id = insertWithPhotos("ACTIVE", 1);
        long photoId = photoIds(id).getFirst();

        for (long target : List.of(id, id + 1000)) {
            for (AbstractMockHttpServletRequestBuilder<?> request : changes(target, photoId)) {
                send(request, OTHER_OWNER, "OWNER")
                        .andExpect(status().isNotFound())
                        .andExpect(jsonPath("$.code").value("LISTING_NOT_FOUND"));
            }
        }
        assertEquals(List.of(photoId), photoIds(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {"TENANT", "ADMIN"})
    void otherRolesGet403(String role) throws Exception {
        long id = insertWithPhotos("ACTIVE", 1);

        for (AbstractMockHttpServletRequestBuilder<?> request : changes(id, photoIds(id).getFirst())) {
            send(request, OWNER, role)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        assertEquals(1, photoIds(id).size());
    }

    @Test
    void noLoginGets401() throws Exception {
        long id = insertWithPhotos("ACTIVE", 1);

        for (AbstractMockHttpServletRequestBuilder<?> request : changes(id, photoIds(id).getFirst())) {
            mockMvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        }
    }

    // The name and the type sent by the client do not count
    @Test
    void badFilesLeaveNothingBehind() throws Exception {
        long id = insert("ACTIVE");
        List<String> before = TestPhotos.filesIn(folder);
        byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"/>".getBytes(StandardCharsets.UTF_8);

        upload(id, svg).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PHOTO_TYPE_INVALID"));
        upload(id, new byte[0]).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        send(multipart(photosOf(id)).file(new MockMultipartFile("photo", TestPhotos.jpeg())), OWNER, "OWNER")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.detail").value("file: is required"));

        assertEquals(0, photoIds(id).size());
        assertEquals(before, TestPhotos.filesIn(folder));
    }

    @Test
    void uploadNeedsMultipart() throws Exception {
        send(post(photosOf(insert("ACTIVE"))).contentType(MediaType.APPLICATION_JSON).content("{}"), OWNER, "OWNER")
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    // An image client asks only for images, the error is still JSON
    @ParameterizedTest
    @ValueSource(strings = {
            "3f0c9a52-7d1e-4b8a-9c36-5e2f81d7a604.jpg", "3F0C9A52-7D1E-4B8A-9C36-5E2F81D7A604.jpg",
            "3f0c9a52-7d1e-4b8a-9c36-5e2f81d7a604", "application.yaml", "x.jpg", "..."
    })
    void unknownPhotoGives404(String name) throws Exception {
        mockMvc.perform(get("/api/listings/photos/{name}", name).accept(MediaType.IMAGE_JPEG))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("PHOTO_NOT_FOUND"));
    }

    private static List<AbstractMockHttpServletRequestBuilder<?>> changes(long id, long photoId) {
        return List.of(
                multipart(photosOf(id)).file(new MockMultipartFile("file", TestPhotos.jpeg())),
                delete(photosOf(id) + "/" + photoId),
                put(photosOf(id) + "/order").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"photoIds\": [" + photoId + "]}"));
    }

    private long insert(String listingStatus) {
        return TestListings.insert(jdbcTemplate, "ROOM", "Photo test", listingStatus, 0);
    }

    private long insertWithPhotos(String listingStatus, int count) {
        long id = insert(listingStatus);
        for (int i = 0; i < count; i++) {
            TestListings.addPhoto(jdbcTemplate, id, "photo-" + i, i);
        }
        return id;
    }

    private List<Long> photoIds(long id) {
        return jdbcTemplate.queryForList(
                "SELECT id FROM listing_photos WHERE listing_id = ? ORDER BY sort_order", Long.class, id);
    }

    private String urlOf(long id) {
        return jdbcTemplate.queryForObject(
                "SELECT url FROM listing_photos WHERE listing_id = ? AND sort_order = 0", String.class, id);
    }

    private static String photosOf(long id) {
        return "/api/listings/" + id + "/photos";
    }

    private ResultActions upload(long id, byte[] file) throws Exception {
        MockMultipartFile part = new MockMultipartFile("file", "../../photo.jpg", "image/jpeg", file);
        return send(multipart(photosOf(id)).file(part), OWNER, "OWNER");
    }

    private ResultActions reorder(long id, String photoIds) throws Exception {
        return send(put(photosOf(id) + "/order").contentType(MediaType.APPLICATION_JSON)
                .content("{\"photoIds\": " + photoIds + "}"), OWNER, "OWNER");
    }

    private ResultActions send(AbstractMockHttpServletRequestBuilder<?> request, long userId, String role)
            throws Exception {
        return mockMvc.perform(request.header("X-User-Id", userId).header("X-User-Role", role));
    }
}
