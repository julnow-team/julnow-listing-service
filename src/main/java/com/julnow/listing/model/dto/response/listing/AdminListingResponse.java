package com.julnow.listing.model.dto.response.listing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.julnow.listing.model.PriceUnit;
import com.julnow.listing.model.listing.ListingStatus;

// One item of GET /api/admin/listings, see docs/api-contract.md "Listings (T38)"
public record AdminListingResponse(
        Long id,
        String code,
        String title,
        String category,
        String subcategory,
        ListingOwnerResponse owner,
        BigDecimal price,
        PriceUnit priceUnit,
        String province,
        ListingStatus status,
        List<ListingFlagResponse> flags,
        Instant createdAt,
        Instant updatedAt) {
}
