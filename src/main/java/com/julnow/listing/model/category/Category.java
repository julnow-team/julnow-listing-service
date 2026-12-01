package com.julnow.listing.model.category;

import java.util.ArrayList;
import java.util.List;

public class Category {

    private Short id;

    private String code;

    // Name in the requested language, or the English name when it has none
    private String name;

    private String imageUrl;

    // Filled by the <collection> in CategoryMapper.xml, empty when the category has none
    private List<Subcategory> subcategories = new ArrayList<>();

    protected Category() {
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

    public String getImageUrl() {
        return imageUrl;
    }

    public List<Subcategory> getSubcategories() {
        return subcategories;
    }
}
