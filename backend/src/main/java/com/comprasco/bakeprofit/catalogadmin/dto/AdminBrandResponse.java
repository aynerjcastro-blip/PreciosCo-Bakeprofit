package com.comprasco.bakeprofit.catalogadmin.dto;

import java.time.LocalDateTime;

import com.comprasco.bakeprofit.catalog.entity.Brand;

/**
 * Marca tal como la ve el administrador en el panel (HT-26, RF43): con su estado y los productos que
 * la usan, que el panel muestra antes de desactivarla o eliminarla (D6).
 */
public record AdminBrandResponse(
        Long id,
        String name,
        Boolean active,
        long productCount,
        LocalDateTime registrationDate) {

    public static AdminBrandResponse from(Brand brand, long productCount) {
        return new AdminBrandResponse(
                brand.getId(),
                brand.getName(),
                Boolean.TRUE.equals(brand.getActive()),
                productCount,
                brand.getRegistrationDate());
    }
}
