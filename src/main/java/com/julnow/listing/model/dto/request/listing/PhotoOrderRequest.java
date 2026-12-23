package com.julnow.listing.model.dto.request.listing;

import java.util.List;

import jakarta.validation.constraints.NotNull;

// Every photo id of the listing, the first one is the cover
public record PhotoOrderRequest(@NotNull List<@NotNull Long> photoIds) {
}
