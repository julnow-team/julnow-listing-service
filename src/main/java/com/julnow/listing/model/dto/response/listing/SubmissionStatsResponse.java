package com.julnow.listing.model.dto.response.listing;

import java.util.List;

// The listings created today in Cambodia
public record SubmissionStatsResponse(
        long submitted,
        long flagged,
        List<FlagCountResponse> flags) {
}
