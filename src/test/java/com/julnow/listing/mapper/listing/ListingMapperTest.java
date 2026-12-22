package com.julnow.listing.mapper.listing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.julnow.listing.TestListings;
import com.julnow.listing.model.PriceUnit;
import com.julnow.listing.model.listing.AmountType;
import com.julnow.listing.model.listing.Availability;
import com.julnow.listing.model.listing.Furnished;
import com.julnow.listing.model.listing.ListingDetail;
import com.julnow.listing.model.listing.ListingPhoto;
import com.julnow.listing.model.listing.ListingSummary;

// Runs against the local Postgres, every test is rolled back
@MybatisTest
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ListingMapperTest {

    @Autowired
    private ListingMapper listingMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void hideExisting() {
        TestListings.hideExisting(jdbcTemplate);
    }

    @Test
    void onlyActiveListings() {
        for (String status : List.of("PENDING_REVIEW", "ACTIVE", "CHANGES_REQUESTED", "REJECTED", "PAUSED")) {
            insert("ROOM", status, status, 0);
        }

        assertEquals(List.of("ACTIVE"), titles(find(null, null, null)));
        assertEquals(1, listingMapper.countActive(null, null, null));
    }

    @Test
    void newestFirst() {
        insert("ROOM", "Old", "ACTIVE", 5);
        insert("ROOM", "New", "ACTIVE", 1);
        insert("ROOM", "Middle", "ACTIVE", 3);

        assertEquals(List.of("New", "Middle", "Old"), titles(find(null, null, null)));
    }

    @Test
    void sameTimeIsOrderedById() {
        insert("ROOM", "First", "ACTIVE", 1);
        insert("ROOM", "Second", "ACTIVE", 1);

        assertEquals(List.of("Second", "First"), titles(find(null, null, null)));
    }

    @Test
    void filterByCategoryAndSubcategory() {
        insert("ROOM", "Room", "ACTIVE", 1);
        insert("CONDO", "Condo", "ACTIVE", 2);
        insert("CAR", "Car", "ACTIVE", 3);

        assertEquals(List.of("Room", "Condo"), titles(find("RENTAL", null, null)));
        assertEquals(List.of("Condo"), titles(find(null, "CONDO", null)));
        assertEquals(List.of(), titles(find("TRAVEL", "CONDO", null)));
        assertEquals(List.of(), titles(find("UNKNOWN", null, null)));
        assertEquals(2, listingMapper.countActive("RENTAL", null, null));
    }

    @Test
    void keywordIsPartOfTheTitleInAnyCase() {
        insert("ROOM", "Studio near AEON Mall", "ACTIVE", 1);
        insert("ROOM", "បន្ទប់ជួលនៅទួលគោក", "ACTIVE", 2);

        assertEquals(List.of("Studio near AEON Mall"), titles(find(null, null, "aeon")));
        assertEquals(List.of("បន្ទប់ជួលនៅទួលគោក"), titles(find(null, null, "ទួលគោក")));
        assertEquals(1, listingMapper.countActive(null, null, "aeon"));
    }

    @Test
    void escapedKeywordIsPlainText() {
        insert("ROOM", "Sale 50% off", "ACTIVE", 1);
        insert("ROOM", "Room 501", "ACTIVE", 2);

        assertEquals(List.of("Sale 50% off"), titles(find(null, null, "50\\%")));
    }

    @Test
    void pages() {
        for (int day = 1; day <= 5; day++) {
            insert("ROOM", "Day " + day, "ACTIVE", day);
        }

        assertEquals(List.of("Day 3", "Day 4"), titles(listingMapper.findActive(null, null, null, 2, 2)));
        assertEquals(List.of(), titles(listingMapper.findActive(null, null, null, 2, 10)));
        assertEquals(5, listingMapper.countActive(null, null, null));
    }

    @Test
    void allFieldsAndCover() {
        long id = insert("ROOM", "Room", "ACTIVE", 1);
        TestListings.addPhoto(jdbcTemplate, id, "https://img.test/2.jpg", 1);
        TestListings.addPhoto(jdbcTemplate, id, "https://img.test/1.jpg", 0);

        List<ListingSummary> listings = find(null, null, null);
        ListingSummary listing = listings.get(0);

        assertEquals(1, listings.size());
        assertEquals(id, listing.getId());
        assertEquals("RENTAL", listing.getCategory());
        assertEquals("ROOM", listing.getSubcategory());
        assertEquals(new BigDecimal("250.00"), listing.getPrice());
        assertEquals(PriceUnit.MONTH, listing.getPriceUnit());
        assertEquals(AmountType.NONE, listing.getDiscountType());
        assertEquals(Availability.AVAILABLE, listing.getAvailability());
        assertEquals("https://img.test/1.jpg", listing.getCoverUrl());
        assertEquals(0, listing.getRatingCount());
        assertNotNull(listing.getCreatedAt());
    }

    @Test
    void noPhotoGivesNoCover() {
        insert("ROOM", "Room", "ACTIVE", 1);

        assertNull(find(null, null, null).get(0).getCoverUrl());
    }

    @Test
    void feePercentOver100IsRejected() {
        long id = insert("ROOM", "Room", "ACTIVE", 1);

        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                "UPDATE listings SET fee_type = 'PERCENT', fee_value = 101 WHERE id = ?", id));
    }

    @Test
    void detailWithPropertyAndPhotosInOrder() {
        long id = insert("ROOM", "Room", "ACTIVE", 1);
        TestListings.addPhoto(jdbcTemplate, id, "https://img.test/3.jpg", 2);
        TestListings.addPhoto(jdbcTemplate, id, "https://img.test/1.jpg", 0);
        TestListings.addPhoto(jdbcTemplate, id, "https://img.test/2.jpg", 1);
        jdbcTemplate.update("""
                INSERT INTO property_details (listing_id, bedrooms, size_m2, furnished, pet_friendly)
                VALUES (?, 2, 28.5, 'PARTLY', FALSE)""", id);
        jdbcTemplate.update("UPDATE listings SET fee_type = 'PERCENT', fee_value = 5, latitude = 11.5499 WHERE id = ?", id);

        ListingDetail listing = listingMapper.findActiveById(id).orElseThrow();

        assertEquals("Room", listing.getTitle());
        assertEquals("RENTAL", listing.getCategory());
        assertEquals("ROOM", listing.getSubcategory());
        assertEquals(AmountType.PERCENT, listing.getFeeType());
        assertEquals(new BigDecimal("5.00"), listing.getFeeValue());
        assertEquals(new BigDecimal("11.549900"), listing.getLatitude());
        assertEquals(List.of("https://img.test/1.jpg", "https://img.test/2.jpg", "https://img.test/3.jpg"),
                listing.getPhotos().stream().map(ListingPhoto::getUrl).toList());
        assertEquals(2, listing.getProperty().getBedrooms());
        assertEquals(new BigDecimal("28.50"), listing.getProperty().getSizeM2());
        assertEquals(Furnished.PARTLY, listing.getProperty().getFurnished());
        assertEquals(false, listing.getProperty().getPetFriendly());
        assertNull(listing.getProperty().getBathrooms());
        assertNull(listing.getVehicle());
    }

    @Test
    void detailWithVehicleAndNoPhoto() {
        long id = insert("CAR", "Car", "ACTIVE", 1);
        jdbcTemplate.update("INSERT INTO vehicle_details (listing_id, make, model, year) VALUES (?, 'Toyota', 'Prius', 2012)", id);

        ListingDetail listing = listingMapper.findActiveById(id).orElseThrow();

        assertEquals("Toyota", listing.getVehicle().getMake());
        assertEquals("Prius", listing.getVehicle().getModel());
        assertEquals(2012, listing.getVehicle().getYear());
        assertNull(listing.getProperty());
        assertTrue(listing.getPhotos().isEmpty());
    }

    // A row with only empty fields has nothing to show
    @Test
    void emptyPropertyRowIsNull() {
        long id = insert("ROOM", "Room", "ACTIVE", 1);
        jdbcTemplate.update("INSERT INTO property_details (listing_id) VALUES (?)", id);

        assertNull(listingMapper.findActiveById(id).orElseThrow().getProperty());
    }

    @Test
    void detailIsEmptyWhenNotActive() {
        for (String status : List.of("PENDING_REVIEW", "CHANGES_REQUESTED", "REJECTED", "PAUSED")) {
            long id = insert("ROOM", "Room", status, 1);

            assertTrue(listingMapper.findActiveById(id).isEmpty(), status);
        }
    }

    private long insert(String subcategory, String title, String status, int daysAgo) {
        return TestListings.insert(jdbcTemplate, subcategory, title, status, daysAgo);
    }

    private List<ListingSummary> find(String category, String subcategory, String keyword) {
        return listingMapper.findActive(category, subcategory, keyword, 10, 0);
    }

    private static List<String> titles(List<ListingSummary> listings) {
        return listings.stream().map(ListingSummary::getTitle).toList();
    }
}
