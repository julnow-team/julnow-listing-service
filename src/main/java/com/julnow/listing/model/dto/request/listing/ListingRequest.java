package com.julnow.listing.model.dto.request.listing;

import java.math.BigDecimal;

import com.julnow.listing.common.SearchText;
import com.julnow.listing.model.PriceUnit;
import com.julnow.listing.model.listing.AmountType;
import com.julnow.listing.model.listing.Availability;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Body of create and edit. No status, owner or rating: the owner can't set them
public record ListingRequest(
        @NotNull @Size(max = 30) String subcategory,
        @NotNull @Size(max = 150) String title,
        @NotNull @Size(max = 5000) String description,
        @NotNull @DecimalMin("0") @DecimalMax("9999999999.99") @Digits(integer = 10, fraction = 2) BigDecimal price,
        PriceUnit priceUnit,
        AmountType discountType,
        @DecimalMin("0") @DecimalMax("9999999999.99") @Digits(integer = 10, fraction = 2) BigDecimal discountValue,
        AmountType feeType,
        @DecimalMin("0") @DecimalMax("9999999999.99") @Digits(integer = 10, fraction = 2) BigDecimal feeValue,
        @Min(1) @Max(32767) Integer maxGuests,
        @NotNull @Size(max = 50) String province,
        @Size(max = 100) String area,
        @Size(max = 255) String address,
        @DecimalMin("-90") @DecimalMax("90") @Digits(integer = 3, fraction = 20) BigDecimal latitude,
        @DecimalMin("-180") @DecimalMax("180") @Digits(integer = 3, fraction = 20) BigDecimal longitude,
        Availability availability,
        @Valid ContactRequest contact,
        @Valid PropertyRequest property,
        @Valid VehicleRequest vehicle) {

    // Empty text becomes null before the checks. No discount or fee is saved as NONE with 0
    public ListingRequest {
        subcategory = SearchText.clean(subcategory);
        title = SearchText.clean(title);
        description = SearchText.clean(description);
        province = SearchText.clean(province);
        area = SearchText.clean(area);
        address = SearchText.clean(address);
        discountType = discountType == null ? AmountType.NONE : discountType;
        discountValue = discountType == AmountType.NONE || discountValue == null ? BigDecimal.ZERO : discountValue;
        feeType = feeType == null ? AmountType.NONE : feeType;
        feeValue = feeType == AmountType.NONE || feeValue == null ? BigDecimal.ZERO : feeValue;
        contact = contact == null ? new ContactRequest(null, null, null, null) : contact;
    }
}
