package com.comprasco.bakeprofit.catalogadmin.service;

import java.util.List;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.catalog.dto.CategoryResponse;
import com.comprasco.bakeprofit.catalog.entity.Category;
import com.comprasco.bakeprofit.catalog.repository.CategoryRepository;
import com.comprasco.bakeprofit.catalog.service.CategoryService;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminCategoryResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;
import com.comprasco.bakeprofit.catalogadmin.entity.CatalogEntityType;
import com.comprasco.bakeprofit.catalogadmin.exception.EntityInUseException;
import com.comprasco.bakeprofit.catalogadmin.repository.CatalogRelationsRepository;
import com.comprasco.bakeprofit.store.rule.StoreDomainPolicy;

/**
 * Administración de categorías desde el panel (HT-26, RF43). No repite ninguna regla: la jerarquía de
 * dos niveles, la unicidad del nombre y las cascadas de activar y desactivar viven en
 * {@link CategoryService}, que este servicio llama. Es el lugar donde D4 (eliminar), D5 (historial) y
 * D6 (conteos y avisos) se suman sin tocar el servicio público.
 */
@Service
@Transactional(readOnly = true)
public class AdminCategoryService {

    private final CategoryService categoryService;
    private final CategoryRepository categoryRepository;
    private final CatalogRelationsRepository relations;
    private final CatalogAuditService audit;
    private final StoreDomainPolicy domainPolicy;

    public AdminCategoryService(CategoryService categoryService, CategoryRepository categoryRepository,
            CatalogRelationsRepository relations, CatalogAuditService audit, StoreDomainPolicy domainPolicy) {
        this.categoryService = categoryService;
        this.categoryRepository = categoryRepository;
        this.relations = relations;
        this.audit = audit;
        this.domainPolicy = domainPolicy;
    }

    /** Detalle (D6): con los conteos de sus relaciones, lo que arrastra activarla o desactivarla y los avisos. */
    public AdminCategoryResponse findById(Long id) {
        return detail(categoryService.findById(id));
    }

    @Transactional
    public AdminCategoryResponse create(String name, Long parentId) {
        CategoryResponse created = categoryService.create(name, parentId);
        AdminCategoryResponse response = findById(created.id());
        audit.record(CatalogEntityType.CATEGORY, response.id(), response.name(), AdminAction.CREATE,
                CatalogAuditDetails.create()
                        .change("nombre", null, response.name())
                        .change("sección raíz", null, response.parentName())
                        .build());
        return response;
    }

    /** Anota los campos que cambiaron con su valor anterior y el nuevo; sin cambios no anota nada. */
    @Transactional
    public AdminCategoryResponse update(Long id, String name, Long parentId) {
        // La vista es un registro inmutable: guarda cómo estaba antes de que el servicio modifique la entidad
        AdminCategoryResponse before = AdminCategoryResponse.from(categoryService.findById(id));
        categoryService.update(id, name, parentId);
        AdminCategoryResponse after = findById(id);
        String details = CatalogAuditDetails.create()
                .change("nombre", before.name(), after.name())
                .change("sección raíz", before.parentName(), after.parentName())
                .build();
        if (details != null) {
            audit.record(CatalogEntityType.CATEGORY, id, after.name(), AdminAction.UPDATE, details);
        }
        return after;
    }

    /** Si es una raíz, activa en cascada sus categorías hijas, tiendas y productos: una sola línea con el conteo. */
    @Transactional
    public void activate(Long id) {
        String name = categoryService.findById(id).getName();
        categoryService.activateCategory(id);
        audit.record(CatalogEntityType.CATEGORY, id, name, AdminAction.ACTIVATE, cascadeDetails(id));
    }

    /** Si es una raíz, desactiva en cascada sus categorías hijas, tiendas y productos: una sola línea con el conteo. */
    @Transactional
    public void deactivate(Long id) {
        String name = categoryService.findById(id).getName();
        categoryService.deactivateCategory(id);
        audit.record(CatalogEntityType.CATEGORY, id, name, AdminAction.DEACTIVATE, cascadeDetails(id));
    }

    /**
     * D4: borrado físico, solo si nada la referencia (categorías hijas, productos, tiendas y objetivos
     * de scraping). Si algo la referencia, 409 con qué y cuántas son, y la sugerencia de desactivarla;
     * la llave foránea de la base es la segunda barrera. El historial solo se anota si el borrado se hizo.
     */
    @Transactional
    public void delete(Long id) {
        Category category = categoryService.findById(id);
        String name = category.getName();
        List<RelationCount> blockers = RelationCount.blocking(relations.relationsOfCategory(id));
        if (!blockers.isEmpty()) {
            throw new EntityInUseException(EntityInUseException.Kind.CATEGORY, name, blockers);
        }
        try {
            categoryRepository.delete(category);
            categoryRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new EntityInUseException(EntityInUseException.Kind.CATEGORY, name);
        }
        audit.record(CatalogEntityType.CATEGORY, id, name, AdminAction.DELETE, null);
    }

    private String cascadeDetails(Long id) {
        return CatalogAuditDetails.create().cascade(relations.cascadeOfCategory(id)).build();
    }

    private AdminCategoryResponse detail(Category category) {
        Long id = category.getId();
        boolean root = category.getParent() == null;
        return AdminCategoryResponse.from(
                category,
                relations.relationsOfCategory(id),
                relations.cascadeOfCategory(id),
                root ? CatalogWarnings.rootCascade() : null,
                renameWarnings(category));
    }

    /** Solo una sección raíz puede ser dominio del procesador; una hoja nunca avisa. */
    private List<String> renameWarnings(Category category) {
        if (category.getParent() != null || !isProcessorDomain(category.getName())) {
            return List.of();
        }
        return List.of(CatalogWarnings.processorDomainRename(category.getName()));
    }

    // Sin ninguna raíz que coincida, unmatchedDomains devuelve todos los dominios configurados, ya normalizados
    private boolean isProcessorDomain(String name) {
        return domainPolicy.unmatchedDomains(List.of()).contains(name.trim().toLowerCase(Locale.ROOT));
    }
}