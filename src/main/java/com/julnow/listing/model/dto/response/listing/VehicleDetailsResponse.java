package com.julnow.listing.model.dto.response.listing;

import com.julnow.listing.model.listing.VehicleDetails;

public record VehicleDetailsResponse(
        String make,
        String model,
        Integer year,
        String spec) {

    public static VehicleDetailsResponse of(VehicleDetails vehicle) {
        if (vehicle == null) {
            return null;
        }
        return new VehicleDetailsResponse(
                vehicle.getMake(),
                vehicle.getModel(),
                vehicle.getYear(),
                vehicle.getSpec());
    }
}
