package com.julnow.listing.model.dto.response.listing;

import java.math.BigDecimal;
import java.time.Instant;

import com.julnow.listing.model.PriceUnit;
import com.julnow.listing.model.listing.AmountType;
import com.julnow.listing.model.listing.Availability;

// One item of GET /api/listings, see docs/api-contract.md "Public listings"
public record ListingSummaryResponse(
        Long id,
        String title,
        String category,
        String subcategory,
        BigDecimal price,
        PriceUnit priceUnit,
        AmountType discountType,
        BigDecimal discountValue,
        String province,
        String area,
        Availability availability,
        String coverUrl,
        BigDecimal ratingAvg,
        Integer ratingCount,
        Instant createdAt) {
}
