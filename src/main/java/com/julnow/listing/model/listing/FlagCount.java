package com.julnow.listing.model.listing;

// How many unresolved flags of one type
public class FlagCount {

    private FlagType flagType;

    private long count;

    protected FlagCount() {
    }

    public FlagType getFlagType() {
        return flagType;
    }

    public long getCount() {
        return count;
    }
}
