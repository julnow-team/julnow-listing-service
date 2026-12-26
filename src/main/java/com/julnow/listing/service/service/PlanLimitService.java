package com.julnow.listing.service.service;

// The listing limit of the owner's plan. Both need a transaction
public interface PlanLimitService {

    // Keeps other changes of the owner's ACTIVE count waiting until the transaction ends
    void lockOwner(Long ownerId);

    // 403 PLAN_REQUIRED without a running plan, 409 LISTING_LIMIT when no more listing fits
    void check(Long ownerId);
}
