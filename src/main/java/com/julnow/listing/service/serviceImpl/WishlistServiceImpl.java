package com.julnow.listing.service.serviceImpl;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.listing.common.ApiException;
import com.julnow.listing.common.SearchText;
import com.julnow.listing.mapper.wishlist.WishlistMapper;
import com.julnow.listing.model.dto.response.PageResponse;
import com.julnow.listing.model.dto.response.listing.ListingSummaryResponse;
import com.julnow.listing.model.dto.response.wishlist.WishlistIdsResponse;
import com.julnow.listing.service.service.WishlistService;

@Service
public class WishlistServiceImpl implements WishlistService {

    private final WishlistMapper wishlistMapper;

    public WishlistServiceImpl(WishlistMapper wishlistMapper) {
        this.wishlistMapper = wishlistMapper;
    }

    @Override
    @Transactional
    public void save(Long userId, Long listingId) {
        // Same 404 as the public detail for a hidden and a missing listing
        wishlistMapper.lockActive(listingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "LISTING_NOT_FOUND", "Listing not found"));
        wishlistMapper.insert(userId, listingId);
    }

    @Override
    @Transactional
    public void remove(Long userId, Long listingId) {
        wishlistMapper.delete(userId, listingId);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ListingSummaryResponse> findAll(Long userId, String category, int page, int size) {
        String categoryCode = SearchText.clean(category);

        List<ListingSummaryResponse> items = wishlistMapper
                .findAll(userId, categoryCode, size, (long) page * size).stream()
                .map(ListingSummaryResponse::of)
                .toList();
        long total = wishlistMapper.countAll(userId, categoryCode);
        return PageResponse.of(items, page, size, total);
    }

    @Override
    @Transactional(readOnly = true)
    public WishlistIdsResponse findListingIds(Long userId) {
        return new WishlistIdsResponse(wishlistMapper.findListingIds(userId));
    }
}
