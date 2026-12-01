package com.comprasco.bakeprofit.catalogadmin.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.comprasco.bakeprofit.catalog.entity.Brand;

/**
 * Marca tal como la ve el administrador en el panel (HT-26, RF43): con su estado y los productos que
 * la usan, que el panel muestra antes de desactivarla o eliminarla (D6).
 *
 * @param renameWarnings avisos que el panel muestra antes de renombrarla (D6); vacío si no hay; no bloquean
 */
public record AdminBrandResponse(
        Long id,
        String name,
        Boolean active,
        long productCount,
        LocalDateTime registrationDate,
        List<String> renameWarnings) {

    public AdminBrandResponse {
        renameWarnings = List.copyOf(renameWarnings);
    }

    /** Fila de un listado: sin avisos, que solo trae el detalle. */
    public static AdminBrandResponse from(Brand brand, long productCount) {
        return from(brand, productCount, List.of());
    }

    public static AdminBrandResponse from(Brand brand, long productCount, List<String> renameWarnings) {
        return new AdminBrandResponse(
                brand.getId(),
                brand.getName(),
                Boolean.TRUE.equals(brand.getActive()),
                productCount,
                brand.getRegistrationDate(),
                renameWarnings);
    }
}