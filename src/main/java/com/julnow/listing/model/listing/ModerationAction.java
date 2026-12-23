package com.julnow.listing.model.listing;

import java.util.Set;

// What an admin can do, from which status and to which one. Same values as the CHECK on moderation_logs.action
public enum ModerationAction {
    APPROVE(ListingStatus.ACTIVE, false, Set.of(ListingStatus.PENDING_REVIEW, ListingStatus.PAUSED)),
    REQUEST_CHANGES(ListingStatus.CHANGES_REQUESTED, true, Set.of(ListingStatus.PENDING_REVIEW)),
    REJECT(ListingStatus.REJECTED, true,
            Set.of(ListingStatus.PENDING_REVIEW, ListingStatus.ACTIVE, ListingStatus.CHANGES_REQUESTED)),
    PAUSE(ListingStatus.PAUSED, true, Set.of(ListingStatus.ACTIVE));

    private final ListingStatus newStatus;
    private final boolean reasonRequired;
    private final Set<ListingStatus> allowedFrom;

    ModerationAction(ListingStatus newStatus, boolean reasonRequired, Set<ListingStatus> allowedFrom) {
        this.newStatus = newStatus;
        this.reasonRequired = reasonRequired;
        this.allowedFrom = allowedFrom;
    }

    public ListingStatus getNewStatus() {
        return newStatus;
    }

    public boolean isReasonRequired() {
        return reasonRequired;
    }

    public boolean isAllowedFrom(ListingStatus status) {
        return allowedFrom.contains(status);
    }
}
