package com.julnow.listing.client;

// GET /internal/owners/{id}/plan, see docs/api-contract.md "Internal endpoints".
// status is null when the owner has no subscription
public record OwnerPlan(Long ownerId, String status, Integer listingLimit) {

    boolean isValidFor(Long id) {
        return id.equals(ownerId) && listingLimit != null && listingLimit >= 0;
    }
}
