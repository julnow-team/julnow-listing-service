package com.julnow.listing.model.listing;

// Listing counts for the admin cards and tabs
public class ListingStats {

    private long pendingReview;

    private long active;

    private long changesRequested;

    private long rejected;

    private long paused;

    // PENDING_REVIEW with at least one unresolved flag
    private long flaggedPending;

    protected ListingStats() {
    }

    public long getPendingReview() {
        return pendingReview;
    }

    public long getActive() {
        return active;
    }

    public long getChangesRequested() {
        return changesRequested;
    }

    public long getRejected() {
        return rejected;
    }

    public long getPaused() {
        return paused;
    }

    public long getFlaggedPending() {
        return flaggedPending;
    }
}
