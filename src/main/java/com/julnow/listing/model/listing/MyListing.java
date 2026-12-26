package com.julnow.listing.model.listing;

import java.time.Instant;

// The owner's own listing: the public detail plus what only the owner sees
public class MyListing extends ListingDetail {

    private ListingStatus status;

    // Only for PAUSED
    private PauseReason pauseReason;

    private String contactName;

    private String contactPhone;

    private String contactEmail;

    private String contactTelegram;

    // Newest decision of an admin, null when there is none
    private ModerationLog moderation;

    private Instant updatedAt;

    protected MyListing() {
    }

    public ListingStatus getStatus() {
        return status;
    }

    public PauseReason getPauseReason() {
        return pauseReason;
    }

    public String getContactName() {
        return contactName;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public String getContactTelegram() {
        return contactTelegram;
    }

    public ModerationLog getModeration() {
        return moderation;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
