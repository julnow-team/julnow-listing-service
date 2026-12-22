package com.julnow.listing.model.dto.response.listing;

import java.math.BigDecimal;

import com.julnow.listing.model.PriceUnit;
import com.julnow.listing.model.listing.AmountType;
import com.julnow.listing.model.listing.Availability;
import com.julnow.listing.model.listing.ListingStatus;

// GET /internal/listings/{id}, only for other services. See docs/api-contract.md "Internal endpoints"
public record InternalListingResponse(
        Long id,
        String title,
        String category,
        Long ownerId,
        ListingStatus status,
        Availability availability,
        BigDecimal price,
        PriceUnit priceUnit,
        AmountType discountType,
        BigDecimal discountValue,
        AmountType feeType,
        BigDecimal feeValue,
        Integer maxGuests) {
}
