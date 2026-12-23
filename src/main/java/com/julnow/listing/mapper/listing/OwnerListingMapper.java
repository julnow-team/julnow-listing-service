package com.julnow.listing.mapper.listing;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.julnow.listing.model.PriceUnit;
import com.julnow.listing.model.dto.request.listing.ListingRequest;
import com.julnow.listing.model.dto.request.listing.PropertyRequest;
import com.julnow.listing.model.dto.request.listing.VehicleRequest;
import com.julnow.listing.model.listing.ListingStatus;
import com.julnow.listing.model.listing.ListingType;
import com.julnow.listing.model.listing.MyListing;
import com.julnow.listing.model.listing.MyListingSummary;
import com.julnow.listing.model.listing.OwnListingState;

// SQL is in resources/mybatis/listing/OwnerListingMapper.xml.
// Every query on a listing has the owner id, so another owner's listing is never found
@Mapper
public interface OwnerListingMapper {

    Optional<ListingType> findType(String subcategory);

    // Any status, newest first. A null status is skipped
    List<MyListingSummary> findAll(@Param("ownerId") Long ownerId,
                                   @Param("status") ListingStatus status,
                                   @Param("limit") int limit,
                                   @Param("offset") long offset);

    long countAll(@Param("ownerId") Long ownerId, @Param("status") ListingStatus status);

    Optional<MyListing> findById(@Param("id") Long id, @Param("ownerId") Long ownerId);

    // Locks the row until the end of the transaction, so an admin can't decide in the middle
    Optional<ListingStatus> lockStatus(@Param("id") Long id, @Param("ownerId") Long ownerId);

    // Only after lockStatus, it does not check the owner
    OwnListingState findCurrentType(Long id);

    // The new listing is always PENDING_REVIEW. Returns its id
    Long insert(@Param("ownerId") Long ownerId,
                @Param("subcategoryId") Integer subcategoryId,
                @Param("priceUnit") PriceUnit priceUnit,
                @Param("listing") ListingRequest listing);

    // Status, owner, rating and featured are not in this update
    void update(@Param("id") Long id,
                @Param("ownerId") Long ownerId,
                @Param("subcategoryId") Integer subcategoryId,
                @Param("priceUnit") PriceUnit priceUnit,
                @Param("listing") ListingRequest listing);

    // CHANGES_REQUESTED back to PENDING_REVIEW. 0 rows when the status is something else
    int resubmit(@Param("id") Long id, @Param("ownerId") Long ownerId);

    void insertProperty(@Param("listingId") Long listingId, @Param("property") PropertyRequest property);

    void insertVehicle(@Param("listingId") Long listingId, @Param("vehicle") VehicleRequest vehicle);

    void deleteProperty(Long listingId);

    void deleteVehicle(Long listingId);
}
