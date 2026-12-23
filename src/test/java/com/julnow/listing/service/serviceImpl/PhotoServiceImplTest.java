package com.julnow.listing.service.serviceImpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import com.julnow.listing.TestListings;
import com.julnow.listing.TestPhotos;
import com.julnow.listing.common.ApiException;
import com.julnow.listing.common.PhotoStorage;
import com.julnow.listing.model.dto.response.listing.MyListingPhotoResponse;
import com.julnow.listing.service.service.PhotoService;

// What happens to the files at the end of a transaction, and two uploads at once. All need a real commit,
// so nothing is rolled back here and the test deletes its own listing and files at the end
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PhotoServiceImplTest {

    // TestListings.insert uses owner 7
    private static final long OWNER = 7;

    @Autowired
    private PhotoService photoService;

    @Autowired
    private PhotoStorage photoStorage;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${julnow.photos.dir}")
    private String folder;

    private long id;
    private List<String> filesBefore;

    @BeforeEach
    void addListing() {
        filesBefore = TestPhotos.filesIn(folder);
        id = TestListings.insert(jdbcTemplate, "ROOM", "Photo files test", "PENDING_REVIEW", 0);
    }

    @AfterEach
    void deleteListing() {
        jdbcTemplate.queryForList("SELECT url FROM listing_photos WHERE listing_id = ?", String.class, id)
                .forEach(photoStorage::delete);
        jdbcTemplate.update("DELETE FROM listings WHERE id = ?", id);
    }

    @Test
    void rollbackLeavesNoFile() {
        transactionTemplate.executeWithoutResult(status -> {
            photoService.add(OWNER, id, photo());
            assertEquals(filesBefore.size() + 1, TestPhotos.filesIn(folder).size());
            status.setRollbackOnly();
        });

        assertEquals(filesBefore, TestPhotos.filesIn(folder));
        assertEquals(0, countPhotos());
    }

    // sort_order 1 is taken, so the insert fails after the file is written
    @Test
    void failedInsertLeavesNoFile() {
        TestListings.addPhoto(jdbcTemplate, id, "https://img.test/gap.jpg", 1);

        assertThrows(RuntimeException.class, () -> photoService.add(OWNER, id, photo()));

        assertEquals(filesBefore, TestPhotos.filesIn(folder));
        assertEquals(1, countPhotos());
    }

    @Test
    void deleteRemovesTheFileOnlyAfterTheCommit() {
        MyListingPhotoResponse photo = photoService.add(OWNER, id, photo()).getFirst();

        transactionTemplate.executeWithoutResult(status -> {
            photoService.delete(OWNER, id, photo.id());
            status.setRollbackOnly();
        });
        assertEquals(filesBefore.size() + 1, TestPhotos.filesIn(folder).size());
        assertEquals(1, countPhotos());

        photoService.delete(OWNER, id, photo.id());
        assertEquals(filesBefore, TestPhotos.filesIn(folder));
        assertEquals(0, countPhotos());
    }

    @Test
    void onlyOneOfTwoUploadsGetsTheLastPlace() throws Exception {
        for (int i = 0; i < 9; i++) {
            TestListings.addPhoto(jdbcTemplate, id, "https://img.test/" + i + ".jpg", i);
        }

        List<CompletableFuture<String>> uploads = Stream.generate(
                () -> CompletableFuture.supplyAsync(this::uploadResult)).limit(2).toList();
        List<String> results = Stream.of(uploads.get(0).get(20, TimeUnit.SECONDS),
                uploads.get(1).get(20, TimeUnit.SECONDS)).sorted().toList();

        assertEquals(List.of("PHOTO_LIMIT", "saved"), results);
        assertEquals(10, countPhotos());
        assertEquals(filesBefore.size() + 1, TestPhotos.filesIn(folder).size());
    }

    // The upload waits for the row and then finds the listing full
    @Test
    void uploadChecksAgainAfterWaiting() throws Exception {
        CompletableFuture<String> upload = transactionTemplate.execute(status -> {
            jdbcTemplate.queryForList("SELECT id FROM listings WHERE id = ? FOR UPDATE", id);
            CompletableFuture<String> waiting = CompletableFuture.supplyAsync(this::uploadResult);
            for (int i = 0; i < 10; i++) {
                TestListings.addPhoto(jdbcTemplate, id, "https://img.test/" + i + ".jpg", i);
            }
            assertFalse(waiting.isDone());
            return waiting;
        });

        assertEquals("PHOTO_LIMIT", upload.get(20, TimeUnit.SECONDS));
        assertEquals(filesBefore, TestPhotos.filesIn(folder));
    }

    private String uploadResult() {
        try {
            photoService.add(OWNER, id, photo());
            return "saved";
        } catch (ApiException e) {
            return e.getCode();
        }
    }

    private static MockMultipartFile photo() {
        return new MockMultipartFile("file", TestPhotos.jpeg());
    }

    private int countPhotos() {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM listing_photos WHERE listing_id = ?", Integer.class, id);
    }
}
