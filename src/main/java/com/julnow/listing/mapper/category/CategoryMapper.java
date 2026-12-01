package com.julnow.listing.mapper.category;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.julnow.listing.model.category.Category;

// SQL is in resources/mybatis/category/CategoryMapper.xml
@Mapper
public interface CategoryMapper {

    // Active categories with their active subcategories, names in the given locale (en fallback).
    // locale must come from LocaleResolver.resolve
    List<Category> findAllActive(String locale);
}
