package com.julnow.listing.model.listing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.julnow.listing.model.PriceUnit;

// What an admin sees in the drawer, any status. It has the contact, so never send it to guests
public class AdminListingDetail {

    private Long id;

    private String title;

    private String description;

    // Codes from the subcategory and its category
    private String category;

    private String subcategory;

    private ListingStatus status;

    // Only for PAUSED
    private PauseReason pauseReason;

    private BigDecimal price;

    private PriceUnit priceUnit;

    private String province;

    private String area;

    private String address;

    private Integer maxGuests;

    private String contactName;

    private String contactPhone;

    // Null when the listing has no property or vehicle details saved
    private PropertyDetails property;

    private VehicleDetails vehicle;

    private List<AdminListingPhoto> photos = new ArrayList<>();

    private Instant createdAt;

    private Instant updatedAt;

    protected AdminListingDetail() {
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getCategory() {
        return category;
    }

    public String getSubcategory() {
        return subcategory;
    }

    public ListingStatus getStatus() {
        return status;
    }

    public PauseReason getPauseReason() {
        return pauseReason;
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

    public String getArea() {
        return area;
    }

    public String getAddress() {
        return address;
    }

    public Integer getMaxGuests() {
        return maxGuests;
    }

    public String getContactName() {
        return contactName;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public PropertyDetails getProperty() {
        return property;
    }

    public VehicleDetails getVehicle() {
        return vehicle;
    }

    public List<AdminListingPhoto> getPhotos() {
        return photos;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
