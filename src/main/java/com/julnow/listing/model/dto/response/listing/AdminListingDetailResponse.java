package com.julnow.listing.model.dto.response.listing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.julnow.listing.model.PriceUnit;
import com.julnow.listing.model.listing.FlagLevel;
import com.julnow.listing.model.listing.ListingStatus;
import com.julnow.listing.model.listing.PauseReason;

// GET /api/admin/listings/{id}, see docs/api-contract.md "Listings (T38)"
public record AdminListingDetailResponse(
        Long id,
        String code,
        String title,
        String description,
        String category,
        String subcategory,
        ListingStatus status,
        PauseReason pauseReason,
        BigDecimal price,
        PriceUnit priceUnit,
        String province,
        String area,
        String address,
        Integer maxGuests,
        ListingContactResponse contact,
        PropertyDetailsResponse property,
        VehicleDetailsResponse vehicle,
        List<String> amenities,
        List<AdminListingPhotoResponse> photos,
        ListingOwnerDetailResponse owner,
        FlagLevel level,
        List<ListingFlagResponse> flags,
        List<ModerationLogResponse> history,
        Instant createdAt,
        Instant updatedAt) {
}
