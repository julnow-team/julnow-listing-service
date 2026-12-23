package com.julnow.listing.mapper.listing;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.julnow.listing.model.listing.ListingFlag;
import com.julnow.listing.model.listing.ModerationAction;
import com.julnow.listing.model.listing.ModerationLog;

// SQL is in resources/mybatis/listing/ModerationMapper.xml
@Mapper
public interface ModerationMapper {

    // Unresolved flags of all these listings. The list can't be empty
    List<ListingFlag> findUnresolvedFlags(@Param("listingIds") List<Long> listingIds);

    void resolveFlags(Long listingId);

    // Newest first
    List<ModerationLog> findLogs(Long listingId);

    void insertLog(@Param("listingId") Long listingId,
                   @Param("adminId") Long adminId,
                   @Param("action") ModerationAction action,
                   @Param("reason") String reason);
}
