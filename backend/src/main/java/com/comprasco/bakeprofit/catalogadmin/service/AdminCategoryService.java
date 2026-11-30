package com.comprasco.bakeprofit.catalogadmin.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.catalog.dto.CategoryResponse;
import com.comprasco.bakeprofit.catalog.service.CategoryService;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminCategoryResponse;

/**
 * Administración de categorías desde el panel (HT-26, RF43). No repite ninguna regla: la jerarquía de
 * dos niveles, la unicidad del nombre y las cascadas de activar y desactivar viven en
 * {@link CategoryService}, que este servicio llama. Es el lugar donde D4 (eliminar), D5 (historial) y
 * D6 (conteos) se suman sin tocar el servicio público.
 */
@Service
@Transactional(readOnly = true)
public class AdminCategoryService {

    private final CategoryService categoryService;

    public AdminCategoryService(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    public AdminCategoryResponse findById(Long id) {
        return AdminCategoryResponse.from(categoryService.findById(id));
    }

    @Transactional
    public AdminCategoryResponse create(String name, Long parentId) {
        CategoryResponse created = categoryService.create(name, parentId);
        return findById(created.id());
    }

    @Transactional
    public AdminCategoryResponse update(Long id, String name, Long parentId) {
        categoryService.update(id, name, parentId);
        return findById(id);
    }

    /** Si es una raíz, activa en cascada sus categorías hijas, tiendas y productos. */
    @Transactional
    public void activate(Long id) {
        categoryService.activateCategory(id);
    }

    /** Si es una raíz, desactiva en cascada sus categorías hijas, tiendas y productos. */
    @Transactional
    public void deactivate(Long id) {
        categoryService.deactivateCategory(id);
    }
}