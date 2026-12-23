package com.julnow.listing.model.dto.response.listing;

import java.time.Instant;

import com.julnow.listing.model.listing.ModerationAction;
import com.julnow.listing.model.listing.ModerationLog;

// What the owner sees of a decision, the admin is not sent
public record ModerationNoteResponse(
        ModerationAction action,
        String reason,
        Instant createdAt) {

    public static ModerationNoteResponse of(ModerationLog log) {
        if (log == null) {
            return null;
        }
        return new ModerationNoteResponse(log.getAction(), log.getReason(), log.getCreatedAt());
    }
}
