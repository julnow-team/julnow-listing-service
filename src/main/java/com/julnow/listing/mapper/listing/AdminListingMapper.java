package com.julnow.listing.mapper.listing;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.julnow.listing.model.listing.AdminListingDetail;
import com.julnow.listing.model.listing.AdminListingSummary;
import com.julnow.listing.model.listing.FlagCount;
import com.julnow.listing.model.listing.ListingStats;
import com.julnow.listing.model.listing.ListingStatus;
import com.julnow.listing.model.listing.PauseReason;

// SQL is in resources/mybatis/listing/AdminListingMapper.xml
@Mapper
public interface AdminListingMapper {

    // Every status, by updated_at. A null filter is skipped.
    // listingId is the keyword when it is a listing id, then the title or the id must match
    List<AdminListingSummary> findAll(@Param("status") ListingStatus status,
                                      @Param("category") String category,
                                      @Param("flagged") Boolean flagged,
                                      @Param("keyword") String keyword,
                                      @Param("listingId") Long listingId,
                                      @Param("oldestFirst") boolean oldestFirst,
                                      @Param("limit") int limit,
                                      @Param("offset") long offset);

    // Same filters as findAll
    long countAll(@Param("status") ListingStatus status,
                  @Param("category") String category,
                  @Param("flagged") Boolean flagged,
                  @Param("keyword") String keyword,
                  @Param("listingId") Long listingId);

    // Any status, with photos
    Optional<AdminListingDetail> findById(Long id);

    // No lock, the owner of a listing never changes
    Optional<Long> findOwnerId(Long id);

    // Locks the row until the end of the transaction, so two admins can't decide at the same time
    Optional<ListingStatus> lockStatus(Long id);

    // pauseReason is null for every status but PAUSED
    void updateStatus(@Param("id") Long id, @Param("status") ListingStatus status,
                      @Param("pauseReason") PauseReason pauseReason);

    ListingStats countStats();

    // Unresolved flags of the listings created today in Cambodia, the biggest count first
    List<FlagCount> countSubmittedFlags();

    // Listings with unresolved flags, HIGH first and then the newest. Only id, title and the codes are filled
    List<AdminListingSummary> findRiskExceptions(int limit);
}
