package com.julnow.listing.model.listing;

import java.math.BigDecimal;
import java.time.Instant;

import com.julnow.listing.model.PriceUnit;

// One row of the public list
public class ListingSummary {

    private Long id;

    private String title;

    // Codes from the subcategory and its category
    private String category;

    private String subcategory;

    private BigDecimal price;

    private PriceUnit priceUnit;

    private AmountType discountType;

    private BigDecimal discountValue;

    private String province;

    private String area;

    private Availability availability;

    // Photo with sort_order 0, null when there is none
    private String coverUrl;

    private BigDecimal ratingAvg;

    private Integer ratingCount;

    private Instant createdAt;

    protected ListingSummary() {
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

    public AmountType getDiscountType() {
        return discountType;
    }

    public BigDecimal getDiscountValue() {
        return discountValue;
    }

    public String getProvince() {
        return province;
    }

    public String getArea() {
        return area;
    }

    public Availability getAvailability() {
        return availability;
    }

    public String getCoverUrl() {
        return coverUrl;
    }

    public BigDecimal getRatingAvg() {
        return ratingAvg;
    }

    public Integer getRatingCount() {
        return ratingCount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
