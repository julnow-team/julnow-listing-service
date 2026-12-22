package com.julnow.listing.service.serviceImpl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.listing.mapper.listing.ListingMapper;
import com.julnow.listing.model.dto.response.PageResponse;
import com.julnow.listing.model.dto.response.listing.ListingSummaryResponse;
import com.julnow.listing.model.listing.ListingSummary;
import com.julnow.listing.service.service.ListingService;

@Service
public class ListingServiceImpl implements ListingService {

    private final ListingMapper listingMapper;

    public ListingServiceImpl(ListingMapper listingMapper) {
        this.listingMapper = listingMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ListingSummaryResponse> findActive(String category, String subcategory, String keyword,
                                                           int page, int size) {
        String categoryCode = clean(category);
        String subcategoryCode = clean(subcategory);
        String text = escapeLike(clean(keyword));

        List<ListingSummaryResponse> items = listingMapper
                .findActive(categoryCode, subcategoryCode, text, size, (long) page * size).stream()
                .map(this::toResponse)
                .toList();
        long total = listingMapper.countActive(categoryCode, subcategoryCode, text);
        return PageResponse.of(items, page, size, total);
    }

    private ListingSummaryResponse toResponse(ListingSummary listing) {
        return new ListingSummaryResponse(
                listing.getId(),
                listing.getTitle(),
                listing.getCategory(),
                listing.getSubcategory(),
                listing.getPrice(),
                listing.getPriceUnit(),
                listing.getDiscountType(),
                listing.getDiscountValue(),
                listing.getProvince(),
                listing.getArea(),
                listing.getAvailability(),
                listing.getCoverUrl(),
                listing.getRatingAvg(),
                listing.getRatingCount(),
                listing.getCreatedAt());
    }

    // Empty means no filter. Postgres can't read the character 0 in a text, so it is removed
    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String text = value.replace("\0", "").trim();
        return text.isEmpty() ? null : text;
    }

    // "50%" must look for the text 50%, not for anything that starts with 50
    private static String escapeLike(String value) {
        if (value == null) {
            return null;
        }
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
