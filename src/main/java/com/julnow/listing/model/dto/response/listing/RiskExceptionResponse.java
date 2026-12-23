package com.julnow.listing.model.dto.response.listing;

import java.util.List;

import com.julnow.listing.model.listing.FlagLevel;

// A listing with unresolved flags on the Overview
public record RiskExceptionResponse(
        Long listingId,
        String code,
        String title,
        String categoryCode,
        String subcategoryCode,
        FlagLevel level,
        List<ListingFlagResponse> flags) {
}
