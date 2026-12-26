package com.julnow.listing.model.dto.response.listing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.julnow.listing.model.PriceUnit;
import com.julnow.listing.model.listing.AmountType;
import com.julnow.listing.model.listing.Availability;
import com.julnow.listing.model.listing.ListingStatus;
import com.julnow.listing.model.listing.PauseReason;

// One own listing in any status, see docs/api-contract.md "Owner listings"
public record MyListingDetailResponse(
        Long id,
        String title,
        String description,
        String category,
        String subcategory,
        ListingStatus status,
        PauseReason pauseReason,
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
        MyListingContactResponse contact,
        List<MyListingPhotoResponse> photos,
        PropertyDetailsResponse property,
        VehicleDetailsResponse vehicle,
        ModerationNoteResponse moderation,
        Instant createdAt,
        Instant updatedAt) {
}
