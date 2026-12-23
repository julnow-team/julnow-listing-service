package com.julnow.listing.model.dto.response.listing;

import com.julnow.listing.model.listing.FlagType;

public record FlagCountResponse(
        FlagType type,
        long count) {
}
