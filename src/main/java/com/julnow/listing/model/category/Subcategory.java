package com.julnow.listing.model.category;

import com.julnow.listing.model.PriceUnit;

public class Subcategory {

    private Short id;

    private String code;

    // Name in the requested language, or the English name when it has none
    private String name;

    private PriceUnit defaultPriceUnit;

    protected Subcategory() {
    }

    public Short getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public PriceUnit getDefaultPriceUnit() {
        return defaultPriceUnit;
    }
}
