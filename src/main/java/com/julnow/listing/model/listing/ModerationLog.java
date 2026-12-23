package com.julnow.listing.model.listing;

import java.time.Instant;

// One decision of an admin
public class ModerationLog {

    private Long id;

    // User id from auth-service
    private Long adminId;

    private ModerationAction action;

    private String reason;

    private Instant createdAt;

    protected ModerationLog() {
    }

    public Long getId() {
        return id;
    }

    public Long getAdminId() {
        return adminId;
    }

    public ModerationAction getAction() {
        return action;
    }

    public String getReason() {
        return reason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
