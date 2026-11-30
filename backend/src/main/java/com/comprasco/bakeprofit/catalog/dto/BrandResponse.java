package com.comprasco.bakeprofit.catalog.dto;

import com.comprasco.bakeprofit.catalog.entity.Brand;

public record BrandResponse(Long id, String name) {
    public static BrandResponse from(Brand brand) {
        return new BrandResponse(brand.getId(), brand.getName());
    }
}
