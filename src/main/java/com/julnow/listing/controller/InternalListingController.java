package com.julnow.listing.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.julnow.listing.model.dto.response.listing.InternalListingResponse;
import com.julnow.listing.service.service.ListingService;

// Only for other services, with the X-Internal-Secret header. The gateway has no route to /internal
@RestController
public class InternalListingController {

    private final ListingService listingService;

    public InternalListingController(ListingService listingService) {
        this.listingService = listingService;
    }

    @GetMapping("/internal/listings/{id:\\d+}")
    public InternalListingResponse listing(@PathVariable Long id) {
        return listingService.findInternalById(id);
    }
}
