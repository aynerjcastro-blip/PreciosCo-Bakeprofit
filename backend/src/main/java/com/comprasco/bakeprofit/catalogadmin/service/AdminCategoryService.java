package com.comprasco.bakeprofit.catalogadmin.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.catalog.dto.CategoryResponse;
import com.comprasco.bakeprofit.catalog.entity.Category;
import com.comprasco.bakeprofit.catalog.repository.CategoryRepository;
import com.comprasco.bakeprofit.catalog.service.CategoryService;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminCategoryResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;
import com.comprasco.bakeprofit.catalogadmin.exception.EntityInUseException;
import com.comprasco.bakeprofit.catalogadmin.repository.CatalogRelationsRepository;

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
    private final CategoryRepository categoryRepository;
    private final CatalogRelationsRepository relations;

    public AdminCategoryService(CategoryService categoryService, CategoryRepository categoryRepository,
            CatalogRelationsRepository relations) {
        this.categoryService = categoryService;
        this.categoryRepository = categoryRepository;
        this.relations = relations;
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

    /**
     * D4: borrado físico, solo si nada la referencia (categorías hijas, productos, tiendas y objetivos
     * de scraping). Si algo la referencia, 409 con qué y cuántas son, y la sugerencia de desactivarla;
     * la llave foránea de la base es la segunda barrera.
     */
    @Transactional
    public void delete(Long id) {
        Category category = categoryService.findById(id);
        List<RelationCount> blockers = RelationCount.blocking(relations.relationsOfCategory(id));
        if (!blockers.isEmpty()) {
            throw new EntityInUseException(EntityInUseException.Kind.CATEGORY, category.getName(), blockers);
        }
        try {
            categoryRepository.delete(category);
            categoryRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new EntityInUseException(EntityInUseException.Kind.CATEGORY, category.getName());
        }
    }
}
