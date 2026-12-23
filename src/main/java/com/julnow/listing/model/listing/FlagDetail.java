package com.julnow.listing.model.listing;

import java.math.BigDecimal;

// The JSON inside listing_flags.detail. Only the fields of the flag type are filled
public record FlagDetail(
        Long matchedListingId,
        Integer matchedPhotos,
        Integer percentAboveAverage,
        BigDecimal areaAveragePrice) {
}
