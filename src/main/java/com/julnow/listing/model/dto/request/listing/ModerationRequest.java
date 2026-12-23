package com.julnow.listing.model.dto.request.listing;

// action is text, so a wrong value can answer ACTION_INVALID
public record ModerationRequest(
        String action,
        String reason) {
}
