package com.julnow.listing.model.dto.response.listing;

import java.math.BigDecimal;

import com.julnow.listing.model.listing.Furnished;

public record PropertyDetailsResponse(
        Integer bedrooms,
        Integer bathrooms,
        BigDecimal sizeM2,
        String floor,
        String facing,
        Furnished furnished,
        Integer buildingAgeYears,
        Boolean petFriendly,
        String bedType) {
}
