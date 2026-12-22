package com.julnow.listing.service.service;

import com.julnow.listing.model.dto.response.PageResponse;
import com.julnow.listing.model.dto.response.listing.InternalListingResponse;
import com.julnow.listing.model.dto.response.listing.ListingDetailResponse;
import com.julnow.listing.model.dto.response.listing.ListingSummaryResponse;

public interface ListingService {

    // GET /api/listings. category, subcategory and keyword can be null or empty
    PageResponse<ListingSummaryResponse> findActive(String category, String subcategory, String keyword,
                                                    int page, int size);

    // GET /api/listings/{id}. 404 LISTING_NOT_FOUND when it does not exist or is not ACTIVE
    ListingDetailResponse findActiveById(Long id);

    // GET /internal/listings/{id}. 404 LISTING_NOT_FOUND when it does not exist,
    // 409 LISTING_NOT_AVAILABLE when it is not ACTIVE
    InternalListingResponse findInternalById(Long id);
}
