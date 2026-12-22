package com.julnow.listing.model.listing;

// sort_order 0 is the cover
public class ListingPhoto {

    private String url;

    private Integer sortOrder;

    protected ListingPhoto() {
    }

    public String getUrl() {
        return url;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }
}
