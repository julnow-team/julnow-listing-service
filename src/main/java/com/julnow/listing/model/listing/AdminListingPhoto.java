package com.julnow.listing.model.listing;

// A photo in the admin drawer
public class AdminListingPhoto {

    private Long id;

    private String url;

    private Integer sortOrder;

    // True when another listing has the same photo
    private boolean duplicate;

    protected AdminListingPhoto() {
    }

    public Long getId() {
        return id;
    }

    public String getUrl() {
        return url;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public boolean isDuplicate() {
        return duplicate;
    }
}
