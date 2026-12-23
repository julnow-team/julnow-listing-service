package com.julnow.listing.model.dto.request.listing;

import com.julnow.listing.common.SearchText;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

// Only for TRAVEL
public record VehicleRequest(
        @Size(max = 50) String make,
        @Size(max = 50) String model,
        @Min(1900) @Max(2100) Integer year,
        @Size(max = 255) String spec) {

    public VehicleRequest {
        make = SearchText.clean(make);
        model = SearchText.clean(model);
        spec = SearchText.clean(spec);
    }
}
