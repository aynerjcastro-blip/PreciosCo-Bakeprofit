package com.comprasco.bakeprofit.catalogadmin.dto;

import java.time.LocalDateTime;

import com.comprasco.bakeprofit.store.entity.Store;

/**
 * Tienda tal como la ve el administrador en el panel (HT-26, RF67). A diferencia de la respuesta
 * pública, trae el estado, el id de su sección y la fecha de registro, que el formulario de edición
 * necesita; en D6 suma los conteos de sus relaciones.
 */
public record AdminStoreResponse(
        Long id,
        String name,
        Boolean active,
        Long categoryId,
        String categoryName,
        LocalDateTime registrationDate) {

    public static AdminStoreResponse from(Store store) {
        return new AdminStoreResponse(
                store.getId(),
                store.getName(),
                store.getActive(),
                store.getCategory().getId(),
                store.getCategory().getName(),
                store.getRegistrationDate());
    }
}