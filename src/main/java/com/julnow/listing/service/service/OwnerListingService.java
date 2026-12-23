package com.julnow.listing.service.service;

import com.julnow.listing.model.dto.request.listing.ListingRequest;
import com.julnow.listing.model.dto.response.PageResponse;
import com.julnow.listing.model.dto.response.listing.MyListingDetailResponse;
import com.julnow.listing.model.dto.response.listing.MyListingSummaryResponse;
import com.julnow.listing.model.listing.ListingStatus;

// ownerId is always the logged in user. Another owner's listing gives 404 LISTING_NOT_FOUND
public interface OwnerListingService {

    // GET /api/listings/mine. status can be null
    PageResponse<MyListingSummaryResponse> findAll(Long ownerId, ListingStatus status, int page, int size);

    // GET /api/listings/mine/{id}
    MyListingDetailResponse findById(Long ownerId, Long id);

    // POST /api/listings, always PENDING_REVIEW
    MyListingDetailResponse create(Long ownerId, ListingRequest request);

    // PUT /api/listings/{id}. 409 STATUS_INVALID unless ACTIVE or CHANGES_REQUESTED
    MyListingDetailResponse update(Long ownerId, Long id, ListingRequest request);

    // POST /api/listings/{id}/resubmit. 409 STATUS_INVALID unless CHANGES_REQUESTED
    MyListingDetailResponse resubmit(Long ownerId, Long id);
}
