package com.julnow.listing.model.dto.response.listing;

import java.time.Instant;

import com.julnow.listing.model.listing.ModerationAction;

// adminName is in auth-service. Null until T31b
public record ModerationLogResponse(
        ModerationAction action,
        String reason,
        String adminName,
        Instant createdAt) {
}
