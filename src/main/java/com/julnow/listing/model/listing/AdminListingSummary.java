package com.julnow.listing.model.listing;

import java.math.BigDecimal;
import java.time.Instant;

import com.julnow.listing.model.PriceUnit;

// One row of the admin list, any status
public class AdminListingSummary {

    private Long id;

    private String title;

    // Codes from the subcategory and its category
    private String category;

    private String subcategory;

    private BigDecimal price;

    private PriceUnit priceUnit;

    private String province;

    private ListingStatus status;

    private Instant createdAt;

    private Instant updatedAt;

    protected AdminListingSummary() {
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

    public String getSubcategory() {
        return subcategory;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public PriceUnit getPriceUnit() {
        return priceUnit;
    }

    public String getProvince() {
        return province;
    }

    public ListingStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
