package com.julnow.listing.model.listing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.julnow.listing.model.PriceUnit;

// What a guest sees on the detail page. No contact and no owner here on purpose
public class ListingDetail {

    private Long id;

    private String title;

    private String description;

    // Codes from the subcategory and its category
    private String category;

    private String subcategory;

    private BigDecimal price;

    private PriceUnit priceUnit;

    private AmountType discountType;

    private BigDecimal discountValue;

    private AmountType feeType;

    private BigDecimal feeValue;

    private Integer maxGuests;

    private String province;

    private String area;

    private String address;

    private BigDecimal latitude;

    private BigDecimal longitude;

    private Availability availability;

    private BigDecimal ratingAvg;

    private Integer ratingCount;

    private List<ListingPhoto> photos = new ArrayList<>();

    // Null when the listing has no property or vehicle details saved
    private PropertyDetails property;

    private VehicleDetails vehicle;

    private Instant createdAt;

    protected ListingDetail() {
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

    public AmountType getFeeType() {
        return feeType;
    }

    public BigDecimal getFeeValue() {
        return feeValue;
    }

    public Integer getMaxGuests() {
        return maxGuests;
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

    public BigDecimal getLatitude() {
        return latitude;
    }

    public BigDecimal getLongitude() {
        return longitude;
    }

    public Availability getAvailability() {
        return availability;
    }

    public BigDecimal getRatingAvg() {
        return ratingAvg;
    }

    public Integer getRatingCount() {
        return ratingCount;
    }

    public List<ListingPhoto> getPhotos() {
        return photos;
    }

    public PropertyDetails getProperty() {
        return property;
    }

    public VehicleDetails getVehicle() {
        return vehicle;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
