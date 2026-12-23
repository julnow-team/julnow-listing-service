package com.julnow.listing.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.julnow.listing.model.dto.request.listing.ModerationRequest;
import com.julnow.listing.model.dto.response.PageResponse;
import com.julnow.listing.model.dto.response.listing.AdminListingDetailResponse;
import com.julnow.listing.model.dto.response.listing.AdminListingResponse;
import com.julnow.listing.model.dto.response.listing.ListingStatsResponse;
import com.julnow.listing.model.listing.ListingStatus;
import com.julnow.listing.service.service.AdminListingService;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// SecurityConfig already asks for the ADMIN role here, each endpoint checks the permission
@RestController
@RequestMapping("/api/admin/listings")
public class AdminListingController {

    private final AdminListingService adminListingService;

    public AdminListingController(AdminListingService adminListingService) {
        this.adminListingService = adminListingService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('LISTINGS_VIEW')")
    public PageResponse<AdminListingResponse> listings(
            @RequestParam(required = false) ListingStatus status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Boolean flagged,
            @RequestParam(required = false) @Size(max = 100) String q,
            @RequestParam(defaultValue = "newest") @Pattern(regexp = "newest|oldest") String sort,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
        return adminListingService.findAll(status, category, flagged, q, "oldest".equals(sort), page, size);
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAuthority('LISTINGS_VIEW')")
    public ListingStatsResponse stats() {
        return adminListingService.stats();
    }

    @GetMapping("/{id:\\d+}")
    @PreAuthorize("hasAuthority('LISTINGS_VIEW')")
    public AdminListingDetailResponse listing(@PathVariable Long id) {
        return adminListingService.findById(id);
    }

    // The admin id comes from the login, never from the body
    @PostMapping("/{id:\\d+}/moderation")
    @PreAuthorize("hasAuthority('LISTINGS_MODERATE')")
    public AdminListingDetailResponse moderate(@AuthenticationPrincipal Long adminId, @PathVariable Long id,
                                               @RequestBody ModerationRequest request) {
        return adminListingService.moderate(adminId, id, request);
    }
}
