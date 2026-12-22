package com.julnow.listing.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.julnow.listing.model.dto.response.PageResponse;
import com.julnow.listing.model.dto.response.listing.ListingSummaryResponse;
import com.julnow.listing.service.service.ListingService;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

// Public: guests can browse, only ACTIVE listings
@RestController
public class ListingController {

    private final ListingService listingService;

    public ListingController(ListingService listingService) {
        this.listingService = listingService;
    }

    @GetMapping("/api/listings")
    public PageResponse<ListingSummaryResponse> listings(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String subcategory,
            @RequestParam(required = false) @Size(max = 100) String q,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
        return listingService.findActive(category, subcategory, q, page, size);
    }
}
