package com.julnow.listing.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.julnow.listing.model.dto.response.PageResponse;
import com.julnow.listing.model.dto.response.listing.ListingSummaryResponse;
import com.julnow.listing.model.dto.response.wishlist.WishlistIdsResponse;
import com.julnow.listing.service.service.WishlistService;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

// The saved listings of the logged in user. The user id always comes from the login
@RestController
@RequestMapping("/api/listings")
@PreAuthorize("hasAnyRole('TENANT', 'OWNER')")
public class WishlistController {

    private final WishlistService wishlistService;

    public WishlistController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @PutMapping("/{id:\\d+}/wishlist")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void save(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        wishlistService.save(userId, id);
    }

    @DeleteMapping("/{id:\\d+}/wishlist")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        wishlistService.remove(userId, id);
    }

    @GetMapping("/wishlist")
    public PageResponse<ListingSummaryResponse> wishlist(
            @AuthenticationPrincipal Long userId,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
        return wishlistService.findAll(userId, category, page, size);
    }

    @GetMapping("/wishlist/ids")
    public WishlistIdsResponse ids(@AuthenticationPrincipal Long userId) {
        return wishlistService.findListingIds(userId);
    }
}
