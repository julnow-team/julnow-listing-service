package com.julnow.listing.model.dto.response.listing;

public record VehicleDetailsResponse(
        String make,
        String model,
        Integer year,
        String spec) {
}
