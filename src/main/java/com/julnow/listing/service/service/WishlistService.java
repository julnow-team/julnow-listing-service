package com.julnow.listing.service.service;

import com.julnow.listing.model.dto.response.PageResponse;
import com.julnow.listing.model.dto.response.listing.ListingSummaryResponse;
import com.julnow.listing.model.dto.response.wishlist.WishlistIdsResponse;

public interface WishlistService {

    // PUT /api/listings/{id}/wishlist. 404 LISTING_NOT_FOUND when it does not exist or is not ACTIVE
    void save(Long userId, Long listingId);

    // DELETE /api/listings/{id}/wishlist. Not saved is not an error
    void remove(Long userId, Long listingId);

    // GET /api/listings/wishlist. category can be null or empty
    PageResponse<ListingSummaryResponse> findAll(Long userId, String category, int page, int size);

    // GET /api/listings/wishlist/ids
    WishlistIdsResponse findListingIds(Long userId);
}
