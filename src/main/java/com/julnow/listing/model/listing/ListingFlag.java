package com.julnow.listing.model.listing;

// One failed check of a listing
public class ListingFlag {

    private Long id;

    private Long listingId;

    private FlagType flagType;

    // JSON text, see FlagDetail. Never send it to the web as it is
    private String detail;

    protected ListingFlag() {
    }

    public Long getId() {
        return id;
    }

    public Long getListingId() {
        return listingId;
    }

    public FlagType getFlagType() {
        return flagType;
    }

    public String getDetail() {
        return detail;
    }
}
