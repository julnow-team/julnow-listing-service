package com.julnow.listing.model.dto.response.listing;

import java.math.BigDecimal;
import java.time.Instant;

import com.julnow.listing.model.PriceUnit;
import com.julnow.listing.model.listing.AmountType;
import com.julnow.listing.model.listing.Availability;
import com.julnow.listing.model.listing.ListingStatus;
import com.julnow.listing.model.listing.PauseReason;

// One item of GET /api/listings/mine, see docs/api-contract.md "Owner listings"
public record MyListingSummaryResponse(
        Long id,
        String title,
        String category,
        String subcategory,
        ListingStatus status,
        PauseReason pauseReason,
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
        ModerationNoteResponse moderation,
        Instant createdAt,
        Instant updatedAt) {
}
