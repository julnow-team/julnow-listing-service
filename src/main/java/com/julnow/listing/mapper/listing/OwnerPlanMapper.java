package com.julnow.listing.mapper.listing;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

// SQL is in resources/mybatis/listing/OwnerPlanMapper.xml
@Mapper
public interface OwnerPlanMapper {

    // One lock per owner until the end of the transaction. Always taken before any listing row
    int lockOwner(Long ownerId);

    int countActive(Long ownerId);

    // ACTIVE to PAUSED with reason BILLING, returns how many
    int pauseForBilling(Long ownerId);

    // The oldest listings paused for BILLING become ACTIVE again, at most limit
    int reinstate(@Param("ownerId") Long ownerId, @Param("limit") int limit);
}
