package com.julnow.listing.service.serviceImpl;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.listing.common.ApiException;
import com.julnow.listing.mapper.listing.ListingMapper;
import com.julnow.listing.model.dto.response.PageResponse;
import com.julnow.listing.model.dto.response.listing.InternalListingResponse;
import com.julnow.listing.model.dto.response.listing.ListingDetailResponse;
import com.julnow.listing.model.dto.response.listing.ListingPhotoResponse;
import com.julnow.listing.model.dto.response.listing.ListingSummaryResponse;
import com.julnow.listing.model.dto.response.listing.PropertyDetailsResponse;
import com.julnow.listing.model.dto.response.listing.VehicleDetailsResponse;
import com.julnow.listing.model.listing.InternalListing;
import com.julnow.listing.model.listing.ListingDetail;
import com.julnow.listing.model.listing.ListingStatus;
import com.julnow.listing.model.listing.ListingSummary;
import com.julnow.listing.model.listing.PropertyDetails;
import com.julnow.listing.model.listing.VehicleDetails;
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

    @Override
    @Transactional(readOnly = true)
    public ListingDetailResponse findActiveById(Long id) {
        return listingMapper.findActiveById(id)
                .map(this::toResponse)
                .orElseThrow(ListingServiceImpl::notFound);
    }

    @Override
    @Transactional(readOnly = true)
    public InternalListingResponse findInternalById(Long id) {
        InternalListing listing = listingMapper.findInternalById(id).orElseThrow(ListingServiceImpl::notFound);
        // A listing that guests can't see can't be booked
        if (listing.getStatus() != ListingStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "LISTING_NOT_AVAILABLE", "Listing is not active");
        }
        return toResponse(listing);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "LISTING_NOT_FOUND", "Listing not found");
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

    private ListingDetailResponse toResponse(ListingDetail listing) {
        List<ListingPhotoResponse> photos = listing.getPhotos().stream()
                .map(photo -> new ListingPhotoResponse(photo.getUrl(), photo.getSortOrder()))
                .toList();
        return new ListingDetailResponse(
                listing.getId(),
                listing.getTitle(),
                listing.getDescription(),
                listing.getCategory(),
                listing.getSubcategory(),
                listing.getPrice(),
                listing.getPriceUnit(),
                listing.getDiscountType(),
                listing.getDiscountValue(),
                listing.getFeeType(),
                listing.getFeeValue(),
                listing.getMaxGuests(),
                listing.getProvince(),
                listing.getArea(),
                listing.getAddress(),
                listing.getLatitude(),
                listing.getLongitude(),
                listing.getAvailability(),
                listing.getRatingAvg(),
                listing.getRatingCount(),
                photos,
                toResponse(listing.getProperty()),
                toResponse(listing.getVehicle()),
                listing.getCreatedAt());
    }

    private InternalListingResponse toResponse(InternalListing listing) {
        return new InternalListingResponse(
                listing.getId(),
                listing.getTitle(),
                listing.getCategory(),
                listing.getOwnerId(),
                listing.getStatus(),
                listing.getAvailability(),
                listing.getPrice(),
                listing.getPriceUnit(),
                listing.getDiscountType(),
                listing.getDiscountValue(),
                listing.getFeeType(),
                listing.getFeeValue(),
                listing.getMaxGuests());
    }

    private PropertyDetailsResponse toResponse(PropertyDetails property) {
        if (property == null) {
            return null;
        }
        return new PropertyDetailsResponse(
                property.getBedrooms(),
                property.getBathrooms(),
                property.getSizeM2(),
                property.getFloor(),
                property.getFacing(),
                property.getFurnished(),
                property.getBuildingAgeYears(),
                property.getPetFriendly(),
                property.getBedType());
    }

    private VehicleDetailsResponse toResponse(VehicleDetails vehicle) {
        if (vehicle == null) {
            return null;
        }
        return new VehicleDetailsResponse(
                vehicle.getMake(),
                vehicle.getModel(),
                vehicle.getYear(),
                vehicle.getSpec());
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
