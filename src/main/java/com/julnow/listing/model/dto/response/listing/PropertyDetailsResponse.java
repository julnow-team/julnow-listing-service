package com.julnow.listing.model.dto.response.listing;

import java.math.BigDecimal;

import com.julnow.listing.model.listing.Furnished;
import com.julnow.listing.model.listing.PropertyDetails;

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

    public static PropertyDetailsResponse of(PropertyDetails property) {
        if (property == null) {
            return null;
        }
        return new PropertyDetailsResponse(
                property.getBedrooms(),
                property.getBathrooms(),
                property.getSizeM2(),
                property.getFloor(),
                property.getFacing(),
                property.getFurnished(),
                property.getBuildingAgeYears(),
                property.getPetFriendly(),
                property.getBedType());
    }
}
