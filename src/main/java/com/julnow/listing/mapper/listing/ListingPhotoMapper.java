package com.julnow.listing.mapper.listing;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.julnow.listing.model.listing.ListingPhoto;

// SQL is in resources/mybatis/listing/ListingPhotoMapper.xml.
// Use it only after OwnerListingMapper.lockStatus, it does not check the owner
@Mapper
public interface ListingPhotoMapper {

    // Sorted, the cover first
    List<ListingPhoto> findAll(Long listingId);

    void insert(@Param("listingId") Long listingId,
                @Param("url") String url,
                @Param("contentHash") String contentHash,
                @Param("sortOrder") int sortOrder);

    void updateSortOrder(@Param("id") Long id, @Param("sortOrder") int sortOrder);

    void delete(Long id);

    void deleteAll(Long listingId);

    // Puts the deleted photos back with the same ids. The place in the list is the new sort_order
    void insertInOrder(@Param("listingId") Long listingId, @Param("photos") List<ListingPhoto> photos);
}
