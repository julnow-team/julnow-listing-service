package com.julnow.listing.model.dto.response.listing;

import java.math.BigDecimal;
import java.time.Instant;

import com.julnow.listing.model.PriceUnit;
import com.julnow.listing.model.listing.AmountType;
import com.julnow.listing.model.listing.Availability;
import com.julnow.listing.model.listing.ListingSummary;

// One item of GET /api/listings and GET /api/listings/wishlist, see docs/api-contract.md "Public listings"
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

    public static ListingSummaryResponse of(ListingSummary listing) {
        return new ListingSummaryResponse(
                listing.getId(),
                listing.getTitle(),
                listing.getCategory(),
                listing.getSubcategory(),
                listing.getPrice(),
                listing.getPriceUnit(),
                listing.getDiscountType(),
                listing.getDiscountValue(),
                listing.getProvince(),
                listing.getArea(),
                listing.getAvailability(),
                listing.getCoverUrl(),
                listing.getRatingAvg(),
                listing.getRatingCount(),
                listing.getCreatedAt());
    }
}
