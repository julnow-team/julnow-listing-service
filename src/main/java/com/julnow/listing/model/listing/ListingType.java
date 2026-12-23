package com.julnow.listing.model.listing;

import com.julnow.listing.model.PriceUnit;

// The subcategory an owner picked, with its category
public class ListingType {

    private Integer subcategoryId;

    // Category code
    private String category;

    private PriceUnit defaultPriceUnit;

    // False when the subcategory or its category is switched off
    private boolean active;

    protected ListingType() {
    }

    public Integer getSubcategoryId() {
        return subcategoryId;
    }

    public String getCategory() {
        return category;
    }

    public PriceUnit getDefaultPriceUnit() {
        return defaultPriceUnit;
    }

    public boolean isActive() {
        return active;
    }
}
