package com.julnow.listing.model.listing;

// Listing counts for the admin Overview, cards and tabs
public class ListingStats {

    private long pendingReview;

    private long active;

    private long changesRequested;

    private long rejected;

    private long paused;

    // PENDING_REVIEW with at least one unresolved flag
    private long flaggedPending;

    // Created today in Cambodia
    private long submitted;

    // Of those, with at least one unresolved flag
    private long flaggedSubmitted;

    // Unresolved flags of every listing
    private long casesFromSystem;

    // Owners whose first approval is in the last 30 days
    private long publishedFirstListing;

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

    public long getSubmitted() {
        return submitted;
    }

    public long getFlaggedSubmitted() {
        return flaggedSubmitted;
    }

    public long getCasesFromSystem() {
        return casesFromSystem;
    }

    public long getPublishedFirstListing() {
        return publishedFirstListing;
    }
}
