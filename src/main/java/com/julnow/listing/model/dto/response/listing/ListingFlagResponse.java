package com.julnow.listing.model.dto.response.listing;

import java.math.BigDecimal;

import com.julnow.listing.model.listing.FlagType;

import com.fasterxml.jackson.annotation.JsonInclude;

// A flag has only the fields of its type, the others are left out
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ListingFlagResponse(
        FlagType type,
        Long matchedListingId,
        Integer matchedPhotos,
        Integer percentAboveAverage,
        BigDecimal areaAveragePrice) {
}
