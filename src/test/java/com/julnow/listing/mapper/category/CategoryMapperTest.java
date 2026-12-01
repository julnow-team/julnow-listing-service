package com.julnow.listing.mapper.category;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.julnow.listing.model.PriceUnit;
import com.julnow.listing.model.category.Category;
import com.julnow.listing.model.category.Subcategory;

// Runs against the local Postgres with the V2 seed, every test is rolled back.
// Change the data first, then query once: MyBatis caches the same query inside one test.
@MybatisTest
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class CategoryMapperTest {

    @Autowired
    private CategoryMapper categoryMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void khmerNames() {
        Category rental = find(categoryMapper.findAllActive("km"), "RENTAL");

        assertEquals("ជួល", rental.getName());
        assertEquals("បន្ទប់", rental.getSubcategories().get(0).getName());
    }

    @Test
    void englishNamesAndFields() {
        Category rental = find(categoryMapper.findAllActive("en"), "RENTAL");
        Subcategory room = rental.getSubcategories().get(0);

        assertEquals("Rental", rental.getName());
        assertNull(rental.getImageUrl());
        assertEquals("ROOM", room.getCode());
        assertEquals("Room", room.getName());
        assertEquals(PriceUnit.MONTH, room.getDefaultPriceUnit());
    }

    @Test
    void missingTranslationFallsBackToEnglish() {
        // A category and subcategory with only an en name
        jdbcTemplate.update("INSERT INTO categories (code, sort_order) VALUES ('TEST_ONLY_EN', 99)");
        jdbcTemplate.update("""
                INSERT INTO category_translations (category_id, locale, name)
                SELECT id, 'en', 'Only English' FROM categories WHERE code = 'TEST_ONLY_EN'""");
        jdbcTemplate.update("""
                INSERT INTO subcategories (category_id, code, default_price_unit)
                SELECT id, 'TEST_SUB_ONLY_EN', 'DAY' FROM categories WHERE code = 'TEST_ONLY_EN'""");
        jdbcTemplate.update("""
                INSERT INTO subcategory_translations (subcategory_id, locale, name)
                SELECT id, 'en', 'Sub English' FROM subcategories WHERE code = 'TEST_SUB_ONLY_EN'""");

        Category category = find(categoryMapper.findAllActive("km"), "TEST_ONLY_EN");

        assertEquals("Only English", category.getName());
        assertEquals("Sub English", category.getSubcategories().get(0).getName());
    }

    @Test
    void localeWithNoRowsGivesEnglish() {
        // zh is not allowed yet, so no zh rows exist
        Category rental = find(categoryMapper.findAllActive("zh"), "RENTAL");

        assertEquals("Rental", rental.getName());
        assertEquals("Room", rental.getSubcategories().get(0).getName());
    }

    @Test
    void inactiveCategoryIsHidden() {
        jdbcTemplate.update("UPDATE categories SET is_active = FALSE WHERE code = 'STAY'");

        assertEquals(List.of("RENTAL", "TRAVEL"), categoryCodes(categoryMapper.findAllActive("en")));
    }

    @Test
    void inactiveSubcategoryIsHidden() {
        jdbcTemplate.update("UPDATE subcategories SET is_active = FALSE WHERE code = 'CONDO'");

        Category rental = find(categoryMapper.findAllActive("en"), "RENTAL");

        assertEquals(List.of("ROOM", "APARTMENT"), subcategoryCodes(rental));
    }

    @Test
    void categoryWithNoActiveSubcategoryHasEmptyList() {
        jdbcTemplate.update("""
                UPDATE subcategories SET is_active = FALSE
                WHERE category_id = (SELECT id FROM categories WHERE code = 'TRAVEL')""");

        Category travel = find(categoryMapper.findAllActive("en"), "TRAVEL");

        assertTrue(travel.getSubcategories().isEmpty());
    }

    @Test
    void seedIsInSortOrder() {
        List<Category> categories = categoryMapper.findAllActive("en");

        assertEquals(List.of("RENTAL", "STAY", "TRAVEL"), categoryCodes(categories));
        assertEquals(List.of("MOTO", "CAR", "BIKE"), subcategoryCodes(find(categories, "TRAVEL")));
    }

    @Test
    void changedSortOrderChangesTheOrder() {
        // Move TRAVEL and BIKE to the front
        jdbcTemplate.update("UPDATE categories SET sort_order = 0 WHERE code = 'TRAVEL'");
        jdbcTemplate.update("UPDATE subcategories SET sort_order = 0 WHERE code = 'BIKE'");

        List<Category> categories = categoryMapper.findAllActive("en");

        assertEquals(List.of("TRAVEL", "RENTAL", "STAY"), categoryCodes(categories));
        assertEquals(List.of("BIKE", "MOTO", "CAR"), subcategoryCodes(find(categories, "TRAVEL")));
    }

    private static Category find(List<Category> categories, String code) {
        return categories.stream().filter(c -> c.getCode().equals(code)).findFirst().orElseThrow();
    }

    private static List<String> categoryCodes(List<Category> categories) {
        return categories.stream().map(Category::getCode).toList();
    }

    private static List<String> subcategoryCodes(Category category) {
        return category.getSubcategories().stream().map(Subcategory::getCode).toList();
    }
}
