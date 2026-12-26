package com.julnow.listing.service.serviceImpl;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.julnow.listing.common.ApiException;
import com.julnow.listing.common.SearchText;
import com.julnow.listing.mapper.listing.AdminListingMapper;
import com.julnow.listing.mapper.listing.ModerationMapper;
import com.julnow.listing.model.dto.request.listing.ModerationRequest;
import com.julnow.listing.model.dto.response.PageResponse;
import com.julnow.listing.model.dto.response.listing.AdminListingDetailResponse;
import com.julnow.listing.model.dto.response.listing.AdminListingPhotoResponse;
import com.julnow.listing.model.dto.response.listing.AdminListingResponse;
import com.julnow.listing.model.dto.response.listing.FlagCountResponse;
import com.julnow.listing.model.dto.response.listing.ListingContactResponse;
import com.julnow.listing.model.dto.response.listing.ListingFlagResponse;
import com.julnow.listing.model.dto.response.listing.ListingStatsResponse;
import com.julnow.listing.model.dto.response.listing.ModerationLogResponse;
import com.julnow.listing.model.dto.response.listing.PropertyDetailsResponse;
import com.julnow.listing.model.dto.response.listing.RiskExceptionResponse;
import com.julnow.listing.model.dto.response.listing.StatResponse;
import com.julnow.listing.model.dto.response.listing.SubmissionStatsResponse;
import com.julnow.listing.model.dto.response.listing.VehicleDetailsResponse;
import com.julnow.listing.model.listing.AdminListingDetail;
import com.julnow.listing.model.listing.AdminListingSummary;
import com.julnow.listing.model.listing.FlagDetail;
import com.julnow.listing.model.listing.FlagLevel;
import com.julnow.listing.model.listing.FlagType;
import com.julnow.listing.model.listing.ListingFlag;
import com.julnow.listing.model.listing.ListingStats;
import com.julnow.listing.model.listing.ListingStatus;
import com.julnow.listing.model.listing.ModerationAction;
import com.julnow.listing.model.listing.PauseReason;
import com.julnow.listing.service.service.AdminListingService;
import com.julnow.listing.service.service.PlanLimitService;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
public class AdminListingServiceImpl implements AdminListingService {

    private static final Logger log = LoggerFactory.getLogger(AdminListingServiceImpl.class);

    private static final String CODE_PREFIX = "JN-";
    private static final int RISK_EXCEPTIONS = 4;
    // 31, JN-31 or jn-31
    private static final Pattern LISTING_ID = Pattern.compile("(?:JN-)?(\\d+)", Pattern.CASE_INSENSITIVE);

    private final AdminListingMapper adminListingMapper;
    private final ModerationMapper moderationMapper;
    private final PlanLimitService planLimitService;
    private final ObjectMapper objectMapper;

    public AdminListingServiceImpl(AdminListingMapper adminListingMapper, ModerationMapper moderationMapper,
                                   PlanLimitService planLimitService, ObjectMapper objectMapper) {
        this.adminListingMapper = adminListingMapper;
        this.moderationMapper = moderationMapper;
        this.planLimitService = planLimitService;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminListingResponse> findAll(ListingStatus status, String category, Boolean flagged,
                                                      String keyword, boolean oldestFirst, int page, int size) {
        String categoryCode = SearchText.clean(category);
        String text = SearchText.clean(keyword);
        Long listingId = parseListingId(text);
        String title = SearchText.escapeLike(text);

        List<AdminListingSummary> listings = adminListingMapper.findAll(
                status, categoryCode, flagged, title, listingId, oldestFirst, size, (long) page * size);
        Map<Long, List<ListingFlag>> flags = findFlags(listings);
        List<AdminListingResponse> items = listings.stream()
                .map(listing -> toResponse(listing, flags.getOrDefault(listing.getId(), List.of())))
                .toList();
        long total = adminListingMapper.countAll(status, categoryCode, flagged, title, listingId);
        return PageResponse.of(items, page, size, total);
    }

    @Override
    @Transactional(readOnly = true)
    public AdminListingDetailResponse findById(Long id) {
        return loadDetail(id);
    }

    @Override
    @Transactional(readOnly = true)
    public ListingStatsResponse stats() {
        ListingStats stats = adminListingMapper.countStats();
        Map<ListingStatus, Long> byStatus = new EnumMap<>(ListingStatus.class);
        byStatus.put(ListingStatus.PENDING_REVIEW, stats.getPendingReview());
        byStatus.put(ListingStatus.ACTIVE, stats.getActive());
        byStatus.put(ListingStatus.CHANGES_REQUESTED, stats.getChangesRequested());
        byStatus.put(ListingStatus.REJECTED, stats.getRejected());
        byStatus.put(ListingStatus.PAUSED, stats.getPaused());
        List<FlagCountResponse> flagCounts = adminListingMapper.countSubmittedFlags().stream()
                .map(flag -> new FlagCountResponse(flag.getFlagType(), flag.getCount()))
                .toList();
        SubmissionStatsResponse submissions =
                new SubmissionStatsResponse(stats.getSubmitted(), stats.getFlaggedSubmitted(), flagCounts);
        // No status history in the database, so there is no change to show
        return new ListingStatsResponse("30d", new StatResponse(stats.getActive(), null), stats.getPaused(),
                submissions, stats.getCasesFromSystem(), stats.getPublishedFirstListing(), findRiskExceptions(),
                byStatus, stats.getFlaggedPending());
    }

    private List<RiskExceptionResponse> findRiskExceptions() {
        List<AdminListingSummary> listings = adminListingMapper.findRiskExceptions(RISK_EXCEPTIONS);
        Map<Long, List<ListingFlag>> flags = findFlags(listings);
        return listings.stream()
                .map(listing -> toRiskException(listing, flags.getOrDefault(listing.getId(), List.of())))
                .toList();
    }

    @Override
    @Transactional
    public AdminListingDetailResponse moderate(Long adminId, Long id, ModerationRequest request) {
        ModerationAction action = parseAction(request.action());
        String reason = checkReason(action, request.reason());

        // APPROVE adds an ACTIVE listing. The owner lock comes before the row lock, or it can deadlock with reinstate
        Long ownerId = null;
        if (action == ModerationAction.APPROVE) {
            ownerId = adminListingMapper.findOwnerId(id).orElseThrow(AdminListingServiceImpl::notFound);
            planLimitService.lockOwner(ownerId);
        }

        // A second admin waits here and then reads the new status
        ListingStatus status = adminListingMapper.lockStatus(id).orElseThrow(AdminListingServiceImpl::notFound);
        if (!action.isAllowedFrom(status)) {
            throw new ApiException(HttpStatus.CONFLICT, "STATUS_INVALID",
                    "This action is not allowed for the current status");
        }
        if (action == ModerationAction.APPROVE) {
            planLimitService.check(ownerId);
        }
        PauseReason pauseReason = action == ModerationAction.PAUSE ? PauseReason.ADMIN : null;
        adminListingMapper.updateStatus(id, action.getNewStatus(), pauseReason);
        moderationMapper.resolveFlags(id);
        moderationMapper.insertLog(id, adminId, action, reason);
        return loadDetail(id);
    }

    private static ModerationAction parseAction(String value) {
        for (ModerationAction action : ModerationAction.values()) {
            if (action.name().equals(value)) {
                return action;
            }
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "ACTION_INVALID", "Action is not valid");
    }

    // Returns the reason to save, null for APPROVE
    private static String checkReason(ModerationAction action, String value) {
        String reason = SearchText.clean(value);
        if (action.isReasonRequired() && reason == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "REASON_REQUIRED", "Reason is required");
        }
        if (reason != null && reason.length() > REASON_MAX) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "REASON_TOO_LONG",
                    "Reason can have at most " + REASON_MAX + " characters");
        }
        return action.isReasonRequired() ? reason : null;
    }

    // Null when the keyword is not a listing id, then only the title is searched
    private static Long parseListingId(String keyword) {
        if (keyword == null) {
            return null;
        }
        Matcher matcher = LISTING_ID.matcher(keyword);
        if (!matcher.matches()) {
            return null;
        }
        try {
            return Long.valueOf(matcher.group(1));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // One query for the whole page
    private Map<Long, List<ListingFlag>> findFlags(List<AdminListingSummary> listings) {
        if (listings.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = listings.stream().map(AdminListingSummary::getId).toList();
        return moderationMapper.findUnresolvedFlags(ids).stream()
                .collect(Collectors.groupingBy(ListingFlag::getListingId));
    }

    private AdminListingDetailResponse loadDetail(Long id) {
        AdminListingDetail listing = adminListingMapper.findById(id).orElseThrow(AdminListingServiceImpl::notFound);
        List<ListingFlag> flags = moderationMapper.findUnresolvedFlags(List.of(id));
        List<ModerationLogResponse> history = moderationMapper.findLogs(id).stream()
                .map(entry -> new ModerationLogResponse(entry.getAction(), entry.getReason(), null, entry.getCreatedAt()))
                .toList();
        return toResponse(listing, flags, history);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "LISTING_NOT_FOUND", "Listing not found");
    }

    // HIGH for 2 or more flags or a banned phone, null with no flags
    private static FlagLevel level(List<ListingFlag> flags) {
        if (flags.isEmpty()) {
            return null;
        }
        boolean bannedPhone = flags.stream().anyMatch(flag -> flag.getFlagType() == FlagType.BANNED_PHONE);
        return flags.size() > 1 || bannedPhone ? FlagLevel.HIGH : FlagLevel.MEDIUM;
    }

    private AdminListingResponse toResponse(AdminListingSummary listing, List<ListingFlag> flags) {
        return new AdminListingResponse(
                listing.getId(),
                CODE_PREFIX + listing.getId(),
                listing.getTitle(),
                listing.getCategory(),
                listing.getSubcategory(),
                null,
                listing.getPrice(),
                listing.getPriceUnit(),
                listing.getProvince(),
                listing.getStatus(),
                flags.stream().map(this::toListFlag).toList(),
                listing.getCreatedAt(),
                listing.getUpdatedAt());
    }

    private RiskExceptionResponse toRiskException(AdminListingSummary listing, List<ListingFlag> flags) {
        return new RiskExceptionResponse(
                listing.getId(),
                CODE_PREFIX + listing.getId(),
                listing.getTitle(),
                listing.getCategory(),
                listing.getSubcategory(),
                level(flags),
                flags.stream().map(this::toListFlag).toList());
    }

    private AdminListingDetailResponse toResponse(AdminListingDetail listing, List<ListingFlag> flags,
                                                  List<ModerationLogResponse> history) {
        List<AdminListingPhotoResponse> photos = listing.getPhotos().stream()
                .map(photo -> new AdminListingPhotoResponse(
                        photo.getId(), photo.getUrl(), photo.getSortOrder(), photo.isDuplicate()))
                .toList();
        return new AdminListingDetailResponse(
                listing.getId(),
                CODE_PREFIX + listing.getId(),
                listing.getTitle(),
                listing.getDescription(),
                listing.getCategory(),
                listing.getSubcategory(),
                listing.getStatus(),
                listing.getPauseReason(),
                listing.getPrice(),
                listing.getPriceUnit(),
                listing.getProvince(),
                listing.getArea(),
                listing.getAddress(),
                listing.getMaxGuests(),
                new ListingContactResponse(listing.getContactName(), listing.getContactPhone()),
                PropertyDetailsResponse.of(listing.getProperty()),
                VehicleDetailsResponse.of(listing.getVehicle()),
                List.of(),
                photos,
                null,
                level(flags),
                flags.stream().map(this::toDetailFlag).toList(),
                history,
                listing.getCreatedAt(),
                listing.getUpdatedAt());
    }

    // The list and the Overview show only the percent
    private ListingFlagResponse toListFlag(ListingFlag flag) {
        Integer percent = flag.getFlagType() == FlagType.PRICE_TOO_HIGH ? readDetail(flag).percentAboveAverage() : null;
        return new ListingFlagResponse(flag.getFlagType(), null, null, percent, null);
    }

    private ListingFlagResponse toDetailFlag(ListingFlag flag) {
        FlagType type = flag.getFlagType();
        return switch (type) {
            case DUPLICATE_PHOTOS -> {
                FlagDetail detail = readDetail(flag);
                yield new ListingFlagResponse(type, detail.matchedListingId(), detail.matchedPhotos(), null, null);
            }
            case PRICE_TOO_HIGH -> {
                FlagDetail detail = readDetail(flag);
                yield new ListingFlagResponse(type, null, null, detail.percentAboveAverage(), detail.areaAveragePrice());
            }
            case BANNED_PHONE -> new ListingFlagResponse(type, null, null, null, null);
        };
    }

    // A broken text must not break the page, then only the flag type is sent
    private FlagDetail readDetail(ListingFlag flag) {
        FlagDetail detail = parseDetail(flag.getDetail());
        if (detail == null) {
            log.warn("Listing flag {} has no readable detail", flag.getId());
            return new FlagDetail(null, null, null, null);
        }
        return detail;
    }

    private FlagDetail parseDetail(String text) {
        if (text == null) {
            return null;
        }
        try {
            return objectMapper.readValue(text, FlagDetail.class);
        } catch (JacksonException e) {
            return null;
        }
    }
}
