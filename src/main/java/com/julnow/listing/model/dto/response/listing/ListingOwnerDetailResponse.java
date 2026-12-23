package com.julnow.listing.model.dto.response.listing;

import java.time.Instant;

// The owner in the drawer. Null until T31b
public record ListingOwnerDetailResponse(
        Long id,
        String fullName,
        String avatarUrl,
        String trust,
        Instant memberSince,
        long activeListings) {
}
