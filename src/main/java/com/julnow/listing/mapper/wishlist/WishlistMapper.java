package com.julnow.listing.mapper.wishlist;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.julnow.listing.model.listing.ListingSummary;

// SQL is in resources/mybatis/wishlist/WishlistMapper.xml.
// Every query on wishlists has the user id, so another user's saves are never found
@Mapper
public interface WishlistMapper {

    // Empty when the listing is not ACTIVE. Keeps it ACTIVE until the end of the transaction
    Optional<Long> lockActive(Long listingId);

    // Does nothing when it is already saved, the first date stays
    void insert(@Param("userId") Long userId, @Param("listingId") Long listingId);

    void delete(@Param("userId") Long userId, @Param("listingId") Long listingId);

    // ACTIVE only, last saved first. A null category is skipped
    List<ListingSummary> findAll(@Param("userId") Long userId,
                                 @Param("category") String category,
                                 @Param("limit") int limit,
                                 @Param("offset") long offset);

    // Same filters as findAll
    long countAll(@Param("userId") Long userId, @Param("category") String category);

    // ACTIVE only, same order as findAll
    List<Long> findListingIds(Long userId);
}
