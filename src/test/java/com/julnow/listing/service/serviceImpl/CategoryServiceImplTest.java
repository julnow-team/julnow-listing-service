package com.julnow.listing.service.serviceImpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.julnow.listing.mapper.category.CategoryMapper;
import com.julnow.listing.model.PriceUnit;
import com.julnow.listing.model.category.Category;
import com.julnow.listing.model.category.Subcategory;
import com.julnow.listing.model.dto.response.category.CategoryResponse;
import com.julnow.listing.model.dto.response.category.SubcategoryResponse;

// No database: the mapper is a mock.
// Build the mocks before when(...): Mockito fails when a mock is stubbed inside another when(...)
class CategoryServiceImplTest {

    private CategoryMapper categoryMapper;
    private CategoryServiceImpl categoryService;

    @BeforeEach
    void setUp() {
        categoryMapper = mock(CategoryMapper.class);
        categoryService = new CategoryServiceImpl(categoryMapper);
    }

    @Test
    void mapsAllFields() {
        Category rental = category("RENTAL", "ជួល", "https://img.test/rental.png",
                subcategory("ROOM", "បន្ទប់", PriceUnit.MONTH));
        when(categoryMapper.findAllActive("km")).thenReturn(List.of(rental));

        List<CategoryResponse> result = categoryService.findAll("km");

        assertEquals(1, result.size());
        CategoryResponse category = result.get(0);
        assertEquals("RENTAL", category.code());
        assertEquals("ជួល", category.name());
        assertEquals("https://img.test/rental.png", category.imageUrl());
        assertEquals(List.of(new SubcategoryResponse("ROOM", "បន្ទប់", PriceUnit.MONTH)), category.subcategories());
    }

    @Test
    void categoryWithNullNameIsSkipped() {
        List<Category> categories = List.of(
                category("RENTAL", "Rental", null),
                category("NO_NAME", null, null),
                category("STAY", "Stay", null));
        when(categoryMapper.findAllActive("en")).thenReturn(categories);

        List<CategoryResponse> result = categoryService.findAll("en");

        assertEquals(List.of("RENTAL", "STAY"), result.stream().map(CategoryResponse::code).toList());
    }

    @Test
    void subcategoryWithNullNameIsSkipped() {
        Category rental = category("RENTAL", "Rental", null,
                subcategory("ROOM", "Room", PriceUnit.MONTH),
                subcategory("NO_NAME", null, PriceUnit.MONTH),
                subcategory("CONDO", "Condo", PriceUnit.MONTH));
        when(categoryMapper.findAllActive("en")).thenReturn(List.of(rental));

        List<SubcategoryResponse> subcategories = categoryService.findAll("en").get(0).subcategories();

        assertEquals(List.of("ROOM", "CONDO"), subcategories.stream().map(SubcategoryResponse::code).toList());
    }

    @Test
    void categoryWithNoSubcategoryIsKept() {
        Category travelRow = category("TRAVEL", "Travel", null);
        when(categoryMapper.findAllActive("en")).thenReturn(List.of(travelRow));

        CategoryResponse travel = categoryService.findAll("en").get(0);

        assertEquals("TRAVEL", travel.code());
        assertNull(travel.imageUrl());
        assertTrue(travel.subcategories().isEmpty());
    }

    private static Category category(String code, String name, String imageUrl, Subcategory... subcategories) {
        Category category = mock(Category.class);
        when(category.getCode()).thenReturn(code);
        when(category.getName()).thenReturn(name);
        when(category.getImageUrl()).thenReturn(imageUrl);
        when(category.getSubcategories()).thenReturn(List.of(subcategories));
        return category;
    }

    private static Subcategory subcategory(String code, String name, PriceUnit priceUnit) {
        Subcategory subcategory = mock(Subcategory.class);
        when(subcategory.getCode()).thenReturn(code);
        when(subcategory.getName()).thenReturn(name);
        when(subcategory.getDefaultPriceUnit()).thenReturn(priceUnit);
        return subcategory;
    }
}
