package com.julnow.listing.model.listing;

// The codes a listing has now, an edit checks them first
public class OwnListingState {

    private String category;

    private String subcategory;

    protected OwnListingState() {
    }

    public String getCategory() {
        return category;
    }

    public String getSubcategory() {
        return subcategory;
    }
}
