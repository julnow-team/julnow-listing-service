package com.julnow.listing.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.julnow.listing.model.dto.request.listing.ListingRequest;
import com.julnow.listing.model.dto.response.PageResponse;
import com.julnow.listing.model.dto.response.listing.MyListingDetailResponse;
import com.julnow.listing.model.dto.response.listing.MyListingSummaryResponse;
import com.julnow.listing.model.listing.ListingStatus;
import com.julnow.listing.service.service.OwnerListingService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

// The owner's own listings. The owner id always comes from the login
@RestController
@RequestMapping("/api/listings")
@PreAuthorize("hasRole('OWNER')")
public class OwnerListingController {

    private final OwnerListingService ownerListingService;

    public OwnerListingController(OwnerListingService ownerListingService) {
        this.ownerListingService = ownerListingService;
    }

    @GetMapping("/mine")
    public PageResponse<MyListingSummaryResponse> mine(
            @AuthenticationPrincipal Long ownerId,
            @RequestParam(required = false) ListingStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
        return ownerListingService.findAll(ownerId, status, page, size);
    }

    @GetMapping("/mine/{id:\\d+}")
    public MyListingDetailResponse myListing(@AuthenticationPrincipal Long ownerId, @PathVariable Long id) {
        return ownerListingService.findById(ownerId, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MyListingDetailResponse create(@AuthenticationPrincipal Long ownerId,
                                          @Valid @RequestBody ListingRequest request) {
        return ownerListingService.create(ownerId, request);
    }

    @PutMapping("/{id:\\d+}")
    public MyListingDetailResponse update(@AuthenticationPrincipal Long ownerId, @PathVariable Long id,
                                          @Valid @RequestBody ListingRequest request) {
        return ownerListingService.update(ownerId, id, request);
    }

    @PostMapping("/{id:\\d+}/resubmit")
    public MyListingDetailResponse resubmit(@AuthenticationPrincipal Long ownerId, @PathVariable Long id) {
        return ownerListingService.resubmit(ownerId, id);
    }
}
