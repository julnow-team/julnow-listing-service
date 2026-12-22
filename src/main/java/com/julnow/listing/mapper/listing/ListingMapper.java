package com.julnow.listing.mapper.listing;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.julnow.listing.model.listing.InternalListing;
import com.julnow.listing.model.listing.ListingDetail;
import com.julnow.listing.model.listing.ListingSummary;

// SQL is in resources/mybatis/listing/ListingMapper.xml
@Mapper
public interface ListingMapper {

    // Public list: ACTIVE only, newest first. A null filter is skipped.
    // % and _ in the keyword must be escaped with a backslash
    List<ListingSummary> findActive(@Param("category") String category,
                                    @Param("subcategory") String subcategory,
                                    @Param("keyword") String keyword,
                                    @Param("limit") int limit,
                                    @Param("offset") long offset);

    // Same filters as findActive
    long countActive(@Param("category") String category,
                     @Param("subcategory") String subcategory,
                     @Param("keyword") String keyword);

    // Public detail with photos. Empty when the listing is not ACTIVE
    Optional<ListingDetail> findActiveById(Long id);

    // For other services: any status, the service checks it
    Optional<InternalListing> findInternalById(Long id);
}
