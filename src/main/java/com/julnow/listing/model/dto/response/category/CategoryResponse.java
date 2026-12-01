package com.julnow.listing.model.dto.response.category;

import java.util.List;

// GET /api/categories, see docs/api-contract.md "Categories". No ids: the apps use the code
public record CategoryResponse(
        String code,
        String name,
        String imageUrl,
        List<SubcategoryResponse> subcategories) {
}
