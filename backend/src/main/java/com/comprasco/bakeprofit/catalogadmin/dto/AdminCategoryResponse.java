package com.comprasco.bakeprofit.catalogadmin.dto;

import java.time.LocalDateTime;

import com.comprasco.bakeprofit.catalog.entity.Category;

/**
 * Categoría tal como la ve el administrador en el panel (HT-26, RF43). A diferencia de la respuesta
 * pública, trae la fecha de registro; en D6 suma los conteos de sus relaciones.
 *
 * @param parentId   id de la sección raíz; null si la categoría es una raíz
 * @param parentName nombre de la sección raíz; null si la categoría es una raíz
 */
public record AdminCategoryResponse(
        Long id,
        String name,
        Boolean active,
        Long parentId,
        String parentName,
        LocalDateTime registrationDate) {

    public static AdminCategoryResponse from(Category category) {
        Category parent = category.getParent();
        return new AdminCategoryResponse(
                category.getId(),
                category.getName(),
                category.getActive(),
                parent != null ? parent.getId() : null,
                parent != null ? parent.getName() : null,
                category.getRegistrationDate());
    }
}