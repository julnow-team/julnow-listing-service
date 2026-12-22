package com.julnow.listing.model.listing;

import java.math.BigDecimal;

// Extra fields of a RENTAL or STAY listing
public class PropertyDetails {

    private Integer bedrooms;

    private Integer bathrooms;

    private BigDecimal sizeM2;

    private String floor;

    private String facing;

    private Furnished furnished;

    private Integer buildingAgeYears;

    private Boolean petFriendly;

    private String bedType;

    protected PropertyDetails() {
    }

    public Integer getBedrooms() {
        return bedrooms;
    }

    public Integer getBathrooms() {
        return bathrooms;
    }

    public BigDecimal getSizeM2() {
        return sizeM2;
    }

    public String getFloor() {
        return floor;
    }

    public String getFacing() {
        return facing;
    }

    public Furnished getFurnished() {
        return furnished;
    }

    public Integer getBuildingAgeYears() {
        return buildingAgeYears;
    }

    public Boolean getPetFriendly() {
        return petFriendly;
    }

    public String getBedType() {
        return bedType;
    }
}
