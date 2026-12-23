package com.julnow.listing.model.dto.response.listing;

import java.util.List;
import java.util.Map;

import com.julnow.listing.model.listing.ListingStatus;

// GET /api/admin/listings/stats, for the Overview and the Listings page
public record ListingStatsResponse(
        String range,
        StatResponse activeListings,
        long pausedListings,
        SubmissionStatsResponse submissions,
        long casesFromSystem,
        long publishedFirstListing,
        List<RiskExceptionResponse> riskExceptions,
        Map<ListingStatus, Long> byStatus,
        long flaggedPending) {
}
