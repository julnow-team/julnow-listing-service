package com.julnow.listing.model.listing;

import java.math.BigDecimal;

import com.julnow.listing.model.PriceUnit;

// What booking-service needs to check a listing and copy its price
public class InternalListing {

    private Long id;

    private String title;

    // Category code
    private String category;

    private Long ownerId;

    private ListingStatus status;

    private Availability availability;

    private BigDecimal price;

    private PriceUnit priceUnit;

    private AmountType discountType;

    private BigDecimal discountValue;

    private AmountType feeType;

    private BigDecimal feeValue;

    private Integer maxGuests;

    protected InternalListing() {
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getCategory() {
        return category;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public ListingStatus getStatus() {
        return status;
    }

    public Availability getAvailability() {
        return availability;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public PriceUnit getPriceUnit() {
        return priceUnit;
    }

    public AmountType getDiscountType() {
        return discountType;
    }

    public BigDecimal getDiscountValue() {
        return discountValue;
    }

    public AmountType getFeeType() {
        return feeType;
    }

    public BigDecimal getFeeValue() {
        return feeValue;
    }

    public Integer getMaxGuests() {
        return maxGuests;
    }
}
