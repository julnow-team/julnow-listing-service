package com.julnow.listing.service.serviceImpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.julnow.listing.common.ApiException;
import com.julnow.listing.mapper.listing.AdminListingMapper;
import com.julnow.listing.mapper.listing.ModerationMapper;
import com.julnow.listing.model.dto.request.listing.ModerationRequest;
import com.julnow.listing.model.dto.response.listing.AdminListingDetailResponse;
import com.julnow.listing.model.dto.response.listing.ListingFlagResponse;
import com.julnow.listing.model.listing.AdminListingDetail;
import com.julnow.listing.model.listing.FlagLevel;
import com.julnow.listing.model.listing.FlagType;
import com.julnow.listing.model.listing.ListingFlag;
import com.julnow.listing.model.listing.ListingStatus;
import com.julnow.listing.model.listing.ModerationAction;
import com.julnow.listing.model.listing.PauseReason;
import com.julnow.listing.service.service.PlanLimitService;

import tools.jackson.databind.ObjectMapper;

// No database: the mappers are mocks
class AdminListingServiceImplTest {

    private static final Long ADMIN = 3L;
    private static final Long LISTING = 31L;

    // The table in docs/api-contract.md: from status, allowed actions
    private static final Map<ListingStatus, Set<ModerationAction>> MOVES = Map.of(
            ListingStatus.PENDING_REVIEW,
            Set.of(ModerationAction.APPROVE, ModerationAction.REQUEST_CHANGES, ModerationAction.REJECT),
            ListingStatus.ACTIVE, Set.of(ModerationAction.PAUSE, ModerationAction.REJECT),
            ListingStatus.CHANGES_REQUESTED, Set.of(ModerationAction.REJECT),
            ListingStatus.PAUSED, Set.of(ModerationAction.APPROVE),
            ListingStatus.REJECTED, Set.of());

    private static final Map<ModerationAction, ListingStatus> NEW_STATUS = Map.of(
            ModerationAction.APPROVE, ListingStatus.ACTIVE,
            ModerationAction.REQUEST_CHANGES, ListingStatus.CHANGES_REQUESTED,
            ModerationAction.REJECT, ListingStatus.REJECTED,
            ModerationAction.PAUSE, ListingStatus.PAUSED);

    private AdminListingMapper adminListingMapper;
    private ModerationMapper moderationMapper;
    private AdminListingServiceImpl service;

    @BeforeEach
    void setUp() {
        resetMappers();
    }

    @Test
    void everyMoveFollowsTheContract() {
        for (ListingStatus from : ListingStatus.values()) {
            for (ModerationAction action : ModerationAction.values()) {
                resetMappers();
                when(adminListingMapper.lockStatus(LISTING)).thenReturn(Optional.of(from));
                String reason = action == ModerationAction.APPROVE ? null : "Because";

                if (MOVES.get(from).contains(action)) {
                    service.moderate(ADMIN, LISTING, new ModerationRequest(action.name(), reason));

                    verify(adminListingMapper).updateStatus(LISTING, NEW_STATUS.get(action),
                            action == ModerationAction.PAUSE ? PauseReason.ADMIN : null);
                    verify(moderationMapper).resolveFlags(LISTING);
                    verify(moderationMapper).insertLog(LISTING, ADMIN, action, reason);
                } else {
                    assertError(HttpStatus.CONFLICT, "STATUS_INVALID", action.name(), reason);
                    verify(adminListingMapper, never()).updateStatus(any(), any(), any());
                    verifyNoInteractions(moderationMapper);
                }
            }
        }
    }

    @Test
    void wrongActionIsCheckedFirst() {
        for (String action : new String[] {null, "", "approve", "DELETE"}) {
            assertError(HttpStatus.BAD_REQUEST, "ACTION_INVALID", action, "a".repeat(501));
        }
        verifyNoInteractions(adminListingMapper);
    }

    @Test
    void reasonIsRequiredExceptForApprove() {
        for (String action : List.of("REQUEST_CHANGES", "REJECT", "PAUSE")) {
            for (String reason : new String[] {null, "", "   ", "\0"}) {
                assertError(HttpStatus.BAD_REQUEST, "REASON_REQUIRED", action, reason);
            }
        }
        verifyNoInteractions(adminListingMapper);
    }

    @Test
    void reasonCanHave500Characters() {
        when(adminListingMapper.lockStatus(LISTING)).thenReturn(Optional.of(ListingStatus.PENDING_REVIEW));
        String longest = "a".repeat(500);

        service.moderate(ADMIN, LISTING, new ModerationRequest("REJECT", "  " + longest + "  "));

        verify(moderationMapper).insertLog(LISTING, ADMIN, ModerationAction.REJECT, longest);
        assertError(HttpStatus.BAD_REQUEST, "REASON_TOO_LONG", "REJECT", longest + "a");
        assertError(HttpStatus.BAD_REQUEST, "REASON_TOO_LONG", "APPROVE", longest + "a");
    }

    @Test
    void approveDoesNotSaveAReason() {
        when(adminListingMapper.lockStatus(LISTING)).thenReturn(Optional.of(ListingStatus.PENDING_REVIEW));

        service.moderate(ADMIN, LISTING, new ModerationRequest("APPROVE", "Looks good"));

        verify(moderationMapper).insertLog(LISTING, ADMIN, ModerationAction.APPROVE, null);
    }

    @Test
    void missingListingIs404() {
        when(adminListingMapper.lockStatus(LISTING)).thenReturn(Optional.empty());

        assertError(HttpStatus.NOT_FOUND, "LISTING_NOT_FOUND", "REJECT", "Because");
        when(adminListingMapper.findOwnerId(LISTING)).thenReturn(Optional.empty());
        assertError(HttpStatus.NOT_FOUND, "LISTING_NOT_FOUND", "APPROVE", null);
    }

    @Test
    void keywordThatLooksLikeAnIdSearchesTheIdToo() {
        for (String keyword : List.of("31", "JN-31", " jn-31 ")) {
            resetMappers();
            service.findAll(null, null, null, keyword, false, 0, 10);
            verify(adminListingMapper).findAll(null, null, null, keyword.trim(), 31L, false, 10, 0);
        }
        // Not an id, or too big for one
        for (String keyword : List.of("room 31", "JN-", "-31", "99999999999999999999")) {
            resetMappers();
            service.findAll(null, null, null, keyword, false, 0, 10);
            verify(adminListingMapper).findAll(null, null, null, keyword, null, false, 10, 0);
        }
    }

    @Test
    void emptyPageDoesNotAskForFlags() {
        service.findAll(null, " ", null, "", true, 2, 10);

        verify(adminListingMapper).findAll(null, null, null, null, null, true, 10, 20);
        verifyNoInteractions(moderationMapper);
    }

    @Test
    void flagsHaveOnlyTheFieldsOfTheirType() {
        String allFields = """
                {"matchedListingId": 7, "matchedPhotos": 4, "percentAboveAverage": 43, "areaAveragePrice": 315, "phone": "012"}""";
        List<ListingFlag> saved = List.of(
                flag(FlagType.DUPLICATE_PHOTOS, allFields),
                flag(FlagType.PRICE_TOO_HIGH, allFields),
                flag(FlagType.BANNED_PHONE, allFields));
        when(moderationMapper.findUnresolvedFlags(List.of(LISTING))).thenReturn(saved);

        List<ListingFlagResponse> flags = service.findById(LISTING).flags();

        ObjectMapper json = new ObjectMapper();
        assertEquals("""
                {"type":"DUPLICATE_PHOTOS","matchedListingId":7,"matchedPhotos":4}""", json.writeValueAsString(flags.get(0)));
        assertEquals("""
                {"type":"PRICE_TOO_HIGH","percentAboveAverage":43,"areaAveragePrice":315}""", json.writeValueAsString(flags.get(1)));
        assertEquals("""
                {"type":"BANNED_PHONE"}""", json.writeValueAsString(flags.get(2)));
    }

    @Test
    void brokenDetailGivesOnlyTheType() {
        for (String detail : new String[] {null, "", "null", "43% too high", "{\"percentAboveAverage\": \"a lot\"}", "[1]"}) {
            List<ListingFlag> saved = List.of(flag(FlagType.PRICE_TOO_HIGH, detail));
            when(moderationMapper.findUnresolvedFlags(List.of(LISTING))).thenReturn(saved);

            assertEquals(List.of(new ListingFlagResponse(FlagType.PRICE_TOO_HIGH, null, null, null, null)),
                    service.findById(LISTING).flags(), detail);
        }
    }

    @Test
    void levelFromTheFlags() {
        assertNull(levelOf());
        assertEquals(FlagLevel.MEDIUM, levelOf(FlagType.PRICE_TOO_HIGH));
        assertEquals(FlagLevel.MEDIUM, levelOf(FlagType.DUPLICATE_PHOTOS));
        assertEquals(FlagLevel.HIGH, levelOf(FlagType.BANNED_PHONE));
        assertEquals(FlagLevel.HIGH, levelOf(FlagType.PRICE_TOO_HIGH, FlagType.DUPLICATE_PHOTOS));
    }

    private FlagLevel levelOf(FlagType... types) {
        List<ListingFlag> flags = List.of(types).stream().map(type -> flag(type, "{}")).toList();
        when(moderationMapper.findUnresolvedFlags(List.of(LISTING))).thenReturn(flags);
        AdminListingDetailResponse listing = service.findById(LISTING);
        return listing.level();
    }

    private void resetMappers() {
        adminListingMapper = mock(AdminListingMapper.class);
        moderationMapper = mock(ModerationMapper.class);
        service = new AdminListingServiceImpl(adminListingMapper, moderationMapper, mock(PlanLimitService.class),
                new ObjectMapper());
        when(adminListingMapper.findOwnerId(LISTING)).thenReturn(Optional.of(7L));
        AdminListingDetail listing = mock(AdminListingDetail.class);
        when(adminListingMapper.findById(LISTING)).thenReturn(Optional.of(listing));
    }

    private static ListingFlag flag(FlagType type, String detail) {
        ListingFlag flag = mock(ListingFlag.class);
        when(flag.getFlagType()).thenReturn(type);
        when(flag.getDetail()).thenReturn(detail);
        return flag;
    }

    private void assertError(HttpStatus status, String code, String action, String reason) {
        ApiException error = assertThrows(ApiException.class,
                () -> service.moderate(ADMIN, LISTING, new ModerationRequest(action, reason)));
        assertEquals(status, error.getStatus());
        assertEquals(code, error.getCode());
    }
}
