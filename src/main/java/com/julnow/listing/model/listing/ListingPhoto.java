package com.julnow.listing.model.listing;

// sort_order 0 is the cover
public class ListingPhoto {

    private Long id;

    private String url;

    // Only read when the owner changes the photos
    private String contentHash;

    private Integer sortOrder;

    protected ListingPhoto() {
    }

    public Long getId() {
        return id;
    }

    public String getUrl() {
        return url;
    }

    public String getContentHash() {
        return contentHash;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }
}
