package com.julnow.listing.model.dto.response.category;

import com.julnow.listing.model.PriceUnit;

public record SubcategoryResponse(
        String code,
        String name,
        PriceUnit defaultPriceUnit) {
}
