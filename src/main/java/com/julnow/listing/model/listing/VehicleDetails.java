package com.julnow.listing.model.listing;

// Extra fields of a TRAVEL listing
public class VehicleDetails {

    private String make;

    private String model;

    private Integer year;

    private String spec;

    protected VehicleDetails() {
    }

    public String getMake() {
        return make;
    }

    public String getModel() {
        return model;
    }

    public Integer getYear() {
        return year;
    }

    public String getSpec() {
        return spec;
    }
}
