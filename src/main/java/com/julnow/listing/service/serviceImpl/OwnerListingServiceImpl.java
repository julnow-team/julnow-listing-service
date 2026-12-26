package com.julnow.listing.service.serviceImpl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.listing.common.ApiException;
import com.julnow.listing.mapper.listing.OwnerListingMapper;
import com.julnow.listing.model.PriceUnit;
import com.julnow.listing.model.dto.request.listing.ListingRequest;
import com.julnow.listing.model.dto.response.PageResponse;
import com.julnow.listing.model.dto.response.listing.ModerationNoteResponse;
import com.julnow.listing.model.dto.response.listing.MyListingContactResponse;
import com.julnow.listing.model.dto.response.listing.MyListingDetailResponse;
import com.julnow.listing.model.dto.response.listing.MyListingPhotoResponse;
import com.julnow.listing.model.dto.response.listing.MyListingSummaryResponse;
import com.julnow.listing.model.dto.response.listing.PropertyDetailsResponse;
import com.julnow.listing.model.dto.response.listing.VehicleDetailsResponse;
import com.julnow.listing.model.listing.AmountType;
import com.julnow.listing.model.listing.ListingStatus;
import com.julnow.listing.model.listing.ListingType;
import com.julnow.listing.model.listing.MyListing;
import com.julnow.listing.model.listing.MyListingSummary;
import com.julnow.listing.model.listing.OwnListingState;
import com.julnow.listing.service.service.OwnerListingService;
import com.julnow.listing.service.service.PlanLimitService;

@Service
public class OwnerListingServiceImpl implements OwnerListingService {

    private static final Set<ListingStatus> EDITABLE = Set.of(ListingStatus.ACTIVE, ListingStatus.CHANGES_REQUESTED);
    private static final String TRAVEL = "TRAVEL";
    private static final BigDecimal MAX_PERCENT = BigDecimal.valueOf(100);

    private final OwnerListingMapper ownerListingMapper;

    private final PlanLimitService planLimitService;

    public OwnerListingServiceImpl(OwnerListingMapper ownerListingMapper, PlanLimitService planLimitService) {
        this.ownerListingMapper = ownerListingMapper;
        this.planLimitService = planLimitService;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MyListingSummaryResponse> findAll(Long ownerId, ListingStatus status, int page, int size) {
        List<MyListingSummaryResponse> items = ownerListingMapper
                .findAll(ownerId, status, size, (long) page * size).stream()
                .map(this::toResponse)
                .toList();
        long total = ownerListingMapper.countAll(ownerId, status);
        return PageResponse.of(items, page, size, total);
    }

    @Override
    @Transactional(readOnly = true)
    public MyListingDetailResponse findById(Long ownerId, Long id) {
        return loadDetail(ownerId, id);
    }

    @Override
    @Transactional
    public MyListingDetailResponse create(Long ownerId, ListingRequest request) {
        ListingType type = findType(request.subcategory());
        if (!type.isActive()) {
            throw invalid("subcategory: is not available");
        }
        check(request, type);
        // Only an early answer for the owner, APPROVE checks again
        planLimitService.check(ownerId);

        Long id = ownerListingMapper.insert(ownerId, type.getSubcategoryId(), priceUnit(request, type), request);
        saveDetails(id, request);
        return loadDetail(ownerId, id);
    }

    @Override
    @Transactional
    public MyListingDetailResponse update(Long ownerId, Long id, ListingRequest request) {
        if (!EDITABLE.contains(lockStatus(ownerId, id))) {
            throw statusInvalid();
        }
        OwnListingState current = ownerListingMapper.findCurrentType(id);
        ListingType type = findType(request.subcategory());
        // A switched off subcategory can stay on the listing that already has it
        if (!type.isActive() && !request.subcategory().equals(current.getSubcategory())) {
            throw invalid("subcategory: is not available");
        }
        if (!type.getCategory().equals(current.getCategory())) {
            throw invalid("subcategory: the category of a listing can't change");
        }
        check(request, type);

        ownerListingMapper.update(id, ownerId, type.getSubcategoryId(), priceUnit(request, type), request);
        ownerListingMapper.deleteProperty(id);
        ownerListingMapper.deleteVehicle(id);
        saveDetails(id, request);
        return loadDetail(ownerId, id);
    }

    @Override
    @Transactional
    public MyListingDetailResponse resubmit(Long ownerId, Long id) {
        if (lockStatus(ownerId, id) != ListingStatus.CHANGES_REQUESTED) {
            throw statusInvalid();
        }
        planLimitService.check(ownerId);
        ownerListingMapper.resubmit(id, ownerId);
        return loadDetail(ownerId, id);
    }

    private ListingStatus lockStatus(Long ownerId, Long id) {
        return ownerListingMapper.lockStatus(id, ownerId).orElseThrow(OwnerListingServiceImpl::notFound);
    }

    private ListingType findType(String subcategory) {
        return ownerListingMapper.findType(subcategory).orElseThrow(() -> invalid("subcategory: is not valid"));
    }

    // The rules that need more than one field
    private static void check(ListingRequest request, ListingType type) {
        if (request.discountType() == AmountType.PERCENT && request.discountValue().compareTo(MAX_PERCENT) > 0) {
            throw invalid("discountValue: a percent is at most 100");
        }
        if (request.feeType() == AmountType.PERCENT && request.feeValue().compareTo(MAX_PERCENT) > 0) {
            throw invalid("feeValue: a percent is at most 100");
        }
        if ((request.latitude() == null) != (request.longitude() == null)) {
            throw invalid("latitude and longitude: send both or none");
        }
        boolean travel = TRAVEL.equals(type.getCategory());
        if (travel && request.property() != null) {
            throw invalid("property: is only for RENTAL and STAY");
        }
        if (!travel && request.vehicle() != null) {
            throw invalid("vehicle: is only for TRAVEL");
        }
    }

    private static PriceUnit priceUnit(ListingRequest request, ListingType type) {
        return request.priceUnit() != null ? request.priceUnit() : type.getDefaultPriceUnit();
    }

    // check() already made sure the details fit the category
    private void saveDetails(Long id, ListingRequest request) {
        if (request.property() != null) {
            ownerListingMapper.insertProperty(id, request.property());
        }
        if (request.vehicle() != null) {
            ownerListingMapper.insertVehicle(id, request.vehicle());
        }
    }

    private MyListingDetailResponse loadDetail(Long ownerId, Long id) {
        MyListing listing = ownerListingMapper.findById(id, ownerId).orElseThrow(OwnerListingServiceImpl::notFound);
        return toResponse(listing);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "LISTING_NOT_FOUND", "Listing not found");
    }

    private static ApiException statusInvalid() {
        return new ApiException(HttpStatus.CONFLICT, "STATUS_INVALID",
                "This action is not allowed for the current status");
    }

    private static ApiException invalid(String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", detail);
    }

    private MyListingSummaryResponse toResponse(MyListingSummary listing) {
        return new MyListingSummaryResponse(
                listing.getId(),
                listing.getTitle(),
                listing.getCategory(),
                listing.getSubcategory(),
                listing.getStatus(),
                listing.getPauseReason(),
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
                ModerationNoteResponse.of(listing.getModeration()),
                listing.getCreatedAt(),
                listing.getUpdatedAt());
    }

    private MyListingDetailResponse toResponse(MyListing listing) {
        List<MyListingPhotoResponse> photos = listing.getPhotos().stream()
                .map(MyListingPhotoResponse::of)
                .toList();
        return new MyListingDetailResponse(
                listing.getId(),
                listing.getTitle(),
                listing.getDescription(),
                listing.getCategory(),
                listing.getSubcategory(),
                listing.getStatus(),
                listing.getPauseReason(),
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
                new MyListingContactResponse(listing.getContactName(), listing.getContactPhone(),
                        listing.getContactEmail(), listing.getContactTelegram()),
                photos,
                PropertyDetailsResponse.of(listing.getProperty()),
                VehicleDetailsResponse.of(listing.getVehicle()),
                ModerationNoteResponse.of(listing.getModeration()),
                listing.getCreatedAt(),
                listing.getUpdatedAt());
    }
}
