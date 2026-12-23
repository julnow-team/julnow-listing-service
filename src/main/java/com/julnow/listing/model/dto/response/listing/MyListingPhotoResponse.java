package com.julnow.listing.model.dto.response.listing;

import com.julnow.listing.model.listing.ListingPhoto;

// A photo as its owner sees it, the id is needed to delete or move it
public record MyListingPhotoResponse(
        Long id,
        String url,
        Integer sortOrder) {

    public static MyListingPhotoResponse of(ListingPhoto photo) {
        return new MyListingPhotoResponse(photo.getId(), photo.getUrl(), photo.getSortOrder());
    }
}
