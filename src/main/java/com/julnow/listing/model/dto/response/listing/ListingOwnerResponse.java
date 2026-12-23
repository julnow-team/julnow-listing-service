package com.julnow.listing.model.dto.response.listing;

// The names are in auth-service. Null until T31b
public record ListingOwnerResponse(
        Long id,
        String fullName,
        String avatarUrl) {
}
