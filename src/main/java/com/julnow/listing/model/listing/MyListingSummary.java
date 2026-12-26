package com.julnow.listing.model.listing;

import java.time.Instant;

// One row of My listings
public class MyListingSummary extends ListingSummary {

    private ListingStatus status;

    // Only for PAUSED
    private PauseReason pauseReason;

    private ModerationLog moderation;

    private Instant updatedAt;

    protected MyListingSummary() {
    }

    public ListingStatus getStatus() {
        return status;
    }

    public PauseReason getPauseReason() {
        return pauseReason;
    }

    public ModerationLog getModeration() {
        return moderation;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
