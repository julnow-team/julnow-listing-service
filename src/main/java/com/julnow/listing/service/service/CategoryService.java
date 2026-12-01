package com.julnow.listing.service.service;

import java.util.List;

import com.julnow.listing.model.dto.response.category.CategoryResponse;

public interface CategoryService {

    // GET /api/categories. locale must come from LocaleResolver.resolve
    List<CategoryResponse> findAll(String locale);
}
