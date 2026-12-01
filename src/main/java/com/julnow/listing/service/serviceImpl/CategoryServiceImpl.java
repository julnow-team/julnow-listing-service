package com.julnow.listing.service.serviceImpl;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.listing.mapper.category.CategoryMapper;
import com.julnow.listing.model.category.Category;
import com.julnow.listing.model.category.Subcategory;
import com.julnow.listing.model.dto.response.category.CategoryResponse;
import com.julnow.listing.model.dto.response.category.SubcategoryResponse;
import com.julnow.listing.service.service.CategoryService;

@Service
public class CategoryServiceImpl implements CategoryService {

    private static final Logger log = LoggerFactory.getLogger(CategoryServiceImpl.class);

    private final CategoryMapper categoryMapper;

    public CategoryServiceImpl(CategoryMapper categoryMapper) {
        this.categoryMapper = categoryMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryResponse> findAll(String locale) {
        return categoryMapper.findAllActive(locale).stream()
                .filter(this::hasName)
                .map(this::toResponse)
                .toList();
    }

    private CategoryResponse toResponse(Category category) {
        List<SubcategoryResponse> subcategories = category.getSubcategories().stream()
                .filter(this::hasName)
                .map(sub -> new SubcategoryResponse(sub.getCode(), sub.getName(), sub.getDefaultPriceUnit()))
                .toList();
        return new CategoryResponse(category.getCode(), category.getName(), category.getImageUrl(), subcategories);
    }

    // The name is null only when the 'en' row is missing. Skip the row so the list still loads
    private boolean hasName(Category category) {
        if (category.getName() == null) {
            log.warn("Category {} has no 'en' name, skipped", category.getCode());
            return false;
        }
        return true;
    }

    private boolean hasName(Subcategory subcategory) {
        if (subcategory.getName() == null) {
            log.warn("Subcategory {} has no 'en' name, skipped", subcategory.getCode());
            return false;
        }
        return true;
    }
}
