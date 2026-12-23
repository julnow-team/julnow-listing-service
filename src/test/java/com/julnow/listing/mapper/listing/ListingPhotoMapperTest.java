package com.julnow.listing.mapper.listing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

import com.julnow.listing.TestListings;
import com.julnow.listing.model.listing.ListingPhoto;

// Against the local Postgres, every test is rolled back
@MybatisTest
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ListingPhotoMapperTest {

    @Autowired
    private ListingPhotoMapper listingPhotoMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // A demo photo has no hash
    @Test
    void insertInOrderKeepsIdUrlAndHash() {
        long id = TestListings.insert(jdbcTemplate, "ROOM", "Room", "ACTIVE", 0);
        listingPhotoMapper.insert(id, "a", "hash-a", 0);
        listingPhotoMapper.insert(id, "b", null, 1);
        List<ListingPhoto> before = listingPhotoMapper.findAll(id);

        listingPhotoMapper.deleteAll(id);
        listingPhotoMapper.insertInOrder(id, before.reversed());

        List<ListingPhoto> after = listingPhotoMapper.findAll(id);
        assertEquals(List.of("b", "a"), after.stream().map(ListingPhoto::getUrl).toList());
        assertEquals(List.of(0, 1), after.stream().map(ListingPhoto::getSortOrder).toList());
        assertEquals(before.reversed().stream().map(ListingPhoto::getId).toList(),
                after.stream().map(ListingPhoto::getId).toList());
        assertEquals("hash-a", after.get(1).getContentHash());
    }

    @Test
    void deleteTouchesOnlyThisListing() {
        long id = TestListings.insert(jdbcTemplate, "ROOM", "Room", "ACTIVE", 0);
        long other = TestListings.insert(jdbcTemplate, "ROOM", "Other", "ACTIVE", 0);
        listingPhotoMapper.insert(id, "a", null, 0);
        listingPhotoMapper.insert(other, "b", null, 0);

        listingPhotoMapper.deleteAll(id);

        assertEquals(0, listingPhotoMapper.findAll(id).size());
        assertEquals(1, listingPhotoMapper.findAll(other).size());
    }
}
