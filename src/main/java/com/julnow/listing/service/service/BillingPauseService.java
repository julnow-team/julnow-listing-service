package com.julnow.listing.service.service;

// Called by auth-service when a plan ends or is paid again
public interface BillingPauseService {

    // Returns how many listings were paused, 0 when the plan is not EXPIRED
    int pause(Long ownerId);

    // Returns how many listings are ACTIVE again
    int reinstate(Long ownerId);
}
