package com.julnow.listing.service.service;

import com.julnow.listing.model.dto.request.listing.ModerationRequest;
import com.julnow.listing.model.dto.response.PageResponse;
import com.julnow.listing.model.dto.response.listing.AdminListingDetailResponse;
import com.julnow.listing.model.dto.response.listing.AdminListingResponse;
import com.julnow.listing.model.dto.response.listing.ListingStatsResponse;
import com.julnow.listing.model.listing.ListingStatus;

public interface AdminListingService {

    int REASON_MAX = 500;

    // GET /api/admin/listings. Every filter can be null, category and keyword also empty
    PageResponse<AdminListingResponse> findAll(ListingStatus status, String category, Boolean flagged, String keyword,
                                               boolean oldestFirst, int page, int size);

    // GET /api/admin/listings/{id}. 404 LISTING_NOT_FOUND when it does not exist
    AdminListingDetailResponse findById(Long id);

    // GET /api/admin/listings/stats
    ListingStatsResponse stats();

    // POST /api/admin/listings/{id}/moderation. 409 STATUS_INVALID when the status does not allow the action
    AdminListingDetailResponse moderate(Long adminId, Long id, ModerationRequest request);
}
