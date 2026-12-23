package com.julnow.listing.model.dto.request.listing;

import java.math.BigDecimal;

import com.julnow.listing.common.SearchText;
import com.julnow.listing.model.listing.Furnished;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

// Only for RENTAL and STAY
public record PropertyRequest(
        @Min(0) @Max(32767) Integer bedrooms,
        @Min(0) @Max(32767) Integer bathrooms,
        @DecimalMin(value = "0", inclusive = false) @DecimalMax("999999.99") @Digits(integer = 6, fraction = 2) BigDecimal sizeM2,
        @Size(max = 20) String floor,
        @Size(max = 20) String facing,
        Furnished furnished,
        @Min(0) @Max(32767) Integer buildingAgeYears,
        Boolean petFriendly,
        @Size(max = 50) String bedType) {

    public PropertyRequest {
        floor = SearchText.clean(floor);
        facing = SearchText.clean(facing);
        bedType = SearchText.clean(bedType);
    }
}
