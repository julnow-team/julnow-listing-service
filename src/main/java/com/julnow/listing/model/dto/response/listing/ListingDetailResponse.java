package com.julnow.listing.model.dto.response.listing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.julnow.listing.model.PriceUnit;
import com.julnow.listing.model.listing.AmountType;
import com.julnow.listing.model.listing.Availability;

// GET /api/listings/{id}, see docs/api-contract.md "Public listings"
public record ListingDetailResponse(
        Long id,
        String title,
        String description,
        String category,
        String subcategory,
        BigDecimal price,
        PriceUnit priceUnit,
        AmountType discountType,
        BigDecimal discountValue,
        AmountType feeType,
        BigDecimal feeValue,
        Integer maxGuests,
        String province,
        String area,
        String address,
        BigDecimal latitude,
        BigDecimal longitude,
        Availability availability,
        BigDecimal ratingAvg,
        Integer ratingCount,
        List<ListingPhotoResponse> photos,
        PropertyDetailsResponse property,
        VehicleDetailsResponse vehicle,
        Instant createdAt) {
}
