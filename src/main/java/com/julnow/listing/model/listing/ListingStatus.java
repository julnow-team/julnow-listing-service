package com.julnow.listing.model.listing;

// Same values as the CHECK on listings.status. Guests see only ACTIVE
public enum ListingStatus {
    PENDING_REVIEW,
    ACTIVE,
    CHANGES_REQUESTED,
    REJECTED,
    PAUSED
}
