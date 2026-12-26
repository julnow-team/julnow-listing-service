package com.julnow.listing.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import com.julnow.listing.model.dto.response.listing.ChangedListingsResponse;
import com.julnow.listing.model.dto.response.listing.InternalListingResponse;
import com.julnow.listing.service.service.BillingPauseService;
import com.julnow.listing.service.service.ListingService;

// Only for other services, with the X-Internal-Secret header. The gateway has no route to /internal
@RestController
public class InternalListingController {

    private final ListingService listingService;

    private final BillingPauseService billingPauseService;

    public InternalListingController(ListingService listingService, BillingPauseService billingPauseService) {
        this.listingService = listingService;
        this.billingPauseService = billingPauseService;
    }

    @GetMapping("/internal/listings/{id:\\d+}")
    public InternalListingResponse listing(@PathVariable Long id) {
        return listingService.findInternalById(id);
    }

    @PostMapping("/internal/owners/{ownerId:\\d+}/listings/pause")
    public ChangedListingsResponse pause(@PathVariable Long ownerId) {
        return new ChangedListingsResponse(billingPauseService.pause(ownerId));
    }

    @PostMapping("/internal/owners/{ownerId:\\d+}/listings/reinstate")
    public ChangedListingsResponse reinstate(@PathVariable Long ownerId) {
        return new ChangedListingsResponse(billingPauseService.reinstate(ownerId));
    }
}
