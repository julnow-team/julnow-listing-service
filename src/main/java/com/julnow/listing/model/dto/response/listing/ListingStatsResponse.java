package com.julnow.listing.model.dto.response.listing;

import java.util.Map;

import com.julnow.listing.model.listing.ListingStatus;

// GET /api/admin/listings/stats. The Overview fields come in T50
public record ListingStatsResponse(
        String range,
        StatResponse activeListings,
        long pausedListings,
        Map<ListingStatus, Long> byStatus,
        long flaggedPending) {
}
