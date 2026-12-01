package com.julnow.listing.controller;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import com.julnow.listing.common.LocaleResolver;
import com.julnow.listing.model.dto.response.category.CategoryResponse;
import com.julnow.listing.service.service.CategoryService;

// Public: no token and no X-User-* headers needed
@RestController
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping("/api/categories")
    public List<CategoryResponse> categories(
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return categoryService.findAll(LocaleResolver.resolve(acceptLanguage));
    }
}
