package com.julnow.listing.service.service;

import com.julnow.listing.model.dto.response.PageResponse;
import com.julnow.listing.model.dto.response.listing.ListingSummaryResponse;

public interface ListingService {

    // GET /api/listings. category, subcategory and keyword can be null or empty
    PageResponse<ListingSummaryResponse> findActive(String category, String subcategory, String keyword,
                                                    int page, int size);
}
