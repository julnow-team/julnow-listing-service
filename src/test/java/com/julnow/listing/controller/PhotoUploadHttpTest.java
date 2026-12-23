package com.julnow.listing.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.julnow.listing.TestListings;
import com.julnow.listing.TestPhotos;
import com.julnow.listing.common.PhotoStorage;

// MockMvc skips the size limits and the multipart parser of Tomcat, so these tests use a real server.
// Nothing is rolled back, the test deletes its own listing and files at the end
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class PhotoUploadHttpTest {

    // TestListings.insert uses owner 7
    private static final String OWNER = "7";
    private static final String FORM = "multipart/form-data; boundary=XX";
    private static final int MB = 1024 * 1024;

    private final HttpClient client = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int port;

    @Value("${julnow.photos.dir}")
    private String folder;

    @Autowired
    private PhotoStorage photoStorage;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long id;
    private List<String> filesBefore;

    @BeforeEach
    void addListing() {
        filesBefore = TestPhotos.filesIn(folder);
        id = TestListings.insert(jdbcTemplate, "ROOM", "Photo http test", "PENDING_REVIEW", 0);
    }

    @AfterEach
    void deleteListing() {
        jdbcTemplate.queryForList("SELECT url FROM listing_photos WHERE listing_id = ?", String.class, id)
                .forEach(photoStorage::delete);
        jdbcTemplate.update("DELETE FROM listings WHERE id = ?", id);
    }

    // Bigger than the 1 MB that Spring allows by default
    @Test
    void normalPhotoIsSavedAndOpens() throws Exception {
        byte[] photo = noise();
        assertTrue(photo.length > 2 * MB);

        assertEquals(201, upload(FORM, part("name=\"file\"; filename=\"a.png\"", photo)).statusCode());

        String url = jdbcTemplate.queryForObject(
                "SELECT url FROM listing_photos WHERE listing_id = ?", String.class, id);
        HttpResponse<byte[]> saved = client.send(HttpRequest.newBuilder(uri(url)).build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, saved.statusCode());
        assertEquals("image/jpeg", saved.headers().firstValue("Content-Type").orElseThrow());
        assertEquals(List.of("nosniff"), saved.headers().allValues("X-Content-Type-Options"));
        assertEquals(900, TestPhotos.decode(saved.body()).getWidth());
    }

    // Over the file limit, over the request limit, and far over it
    @ParameterizedTest
    @ValueSource(ints = {10 * MB + 1, 12 * MB, 18 * MB})
    void tooBigFileGives413(int size) throws Exception {
        assertError(413, "PHOTO_TOO_LARGE", upload(FORM, part("name=\"file\"; filename=\"a.jpg\"", new byte[size])));
    }

    @Test
    void badFormsGive400() throws Exception {
        byte[] photo = TestPhotos.jpeg();
        byte[] cut = "--XX\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.jpg\"\r\n\r\nabc"
                .getBytes(StandardCharsets.US_ASCII);

        assertError(400, "VALIDATION_FAILED", upload("multipart/form-data", part("name=\"file\"; filename=\"a\"", photo)));
        assertError(400, "VALIDATION_FAILED", upload(FORM, new byte[0]));
        assertError(400, "VALIDATION_FAILED", upload(FORM, cut));
        assertError(400, "VALIDATION_FAILED", upload(FORM, part("name=\"other\"; filename=\"a\"", photo)));
        // A text field, not a file
        assertError(400, "VALIDATION_FAILED", upload(FORM, part("name=\"file\"", "hello".getBytes())));
        assertError(400, "VALIDATION_FAILED", upload(FORM, part("name=\"file\"; filename=\"a\"", new byte[0])));
    }

    // The JSON endpoints answer as before
    @Test
    void wrongContentTypeGives415() throws Exception {
        byte[] form = part("name=\"file\"; filename=\"a.jpg\"", TestPhotos.jpeg());

        assertError(415, "UNSUPPORTED_MEDIA_TYPE", upload("application/json", "{}".getBytes()));
        assertError(415, "UNSUPPORTED_MEDIA_TYPE", upload("multipart/mixed; boundary=XX", form));
        assertError(415, "UNSUPPORTED_MEDIA_TYPE", send("POST", "/api/listings", FORM, form));
        assertError(415, "UNSUPPORTED_MEDIA_TYPE", send("POST", "/api/listings", "multipart/form-data", form));
        assertError(415, "UNSUPPORTED_MEDIA_TYPE", send("PUT", "/api/listings/" + id + "/photos/order", FORM, form));
        assertError(400, "VALIDATION_FAILED", send("POST", "/api/listings", "application/json", "{".getBytes()));
    }

    private void assertError(int status, String code, HttpResponse<String> response) {
        assertEquals(status, response.statusCode(), response.body());
        assertTrue(response.body().startsWith("{\"code\":\"" + code + "\",\"detail\":\""), response.body());
        // Nothing about the server in the text
        assertFalse(response.body().contains("Exception"), response.body());
        assertFalse(response.body().contains("\\"), response.body());
        assertEquals(filesBefore, TestPhotos.filesIn(folder));
    }

    // Random pixels, so the PNG can't be made small
    private static byte[] noise() {
        BufferedImage image = new BufferedImage(900, 900, BufferedImage.TYPE_INT_RGB);
        Random random = new Random(1);
        for (int x = 0; x < 900; x++) {
            for (int y = 0; y < 900; y++) {
                image.setRGB(x, y, random.nextInt());
            }
        }
        return TestPhotos.encode(image, "png");
    }

    private static byte[] part(String disposition, byte[] content) {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.writeBytes(("--XX\r\nContent-Disposition: form-data; " + disposition + "\r\n\r\n")
                .getBytes(StandardCharsets.US_ASCII));
        body.writeBytes(content);
        body.writeBytes("\r\n--XX--\r\n".getBytes(StandardCharsets.US_ASCII));
        return body.toByteArray();
    }

    private HttpResponse<String> upload(String contentType, byte[] body) throws Exception {
        return send("POST", "/api/listings/" + id + "/photos", contentType, body);
    }

    private HttpResponse<String> send(String method, String path, String contentType, byte[] body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", contentType)
                .header("X-User-Id", OWNER)
                .header("X-User-Role", "OWNER")
                .method(method, HttpRequest.BodyPublishers.ofByteArray(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
