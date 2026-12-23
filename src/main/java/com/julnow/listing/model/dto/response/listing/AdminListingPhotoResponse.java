package com.julnow.listing.model.dto.response.listing;

public record AdminListingPhotoResponse(
        Long id,
        String url,
        Integer sortOrder,
        boolean duplicate) {
}
