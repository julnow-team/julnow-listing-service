package com.julnow.listing.model.dto.response.listing;

import java.math.BigDecimal;

// change is the percent against the period before, null when it is not known
public record StatResponse(
        long value,
        BigDecimal change) {
}
