package com.julnow.listing.model.dto.response.wishlist;

import java.util.List;

// GET /api/listings/wishlist/ids, the app fills the hearts with it
public record WishlistIdsResponse(List<Long> listingIds) {
}
