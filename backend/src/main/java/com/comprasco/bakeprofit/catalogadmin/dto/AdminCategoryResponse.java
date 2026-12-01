package com.comprasco.bakeprofit.catalogadmin.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.comprasco.bakeprofit.catalog.entity.Category;

/**
 * Categoría tal como la ve el administrador en el panel (HT-26, RF43). A diferencia de la respuesta
 * pública, trae la fecha de registro y, en el detalle (D6), los conteos y los avisos.
 *
 * @param parentId       id de la sección raíz; null si la categoría es una raíz
 * @param parentName     nombre de la sección raíz; null si la categoría es una raíz
 * @param relations      lo que referencia a la categoría: hijas, productos, tiendas y objetivos de scraping
 * @param cascade        lo que activar o desactivar la categoría cambia en bloque: hijas, productos y tiendas
 * @param cascadeWarning aviso para activar o desactivar una sección raíz; null en una categoría hoja
 * @param renameWarnings avisos antes de renombrarla (la raíz que el procesador usa como dominio); no bloquean
 */
public record AdminCategoryResponse(
        Long id,
        String name,
        Boolean active,
        Long parentId,
        String parentName,
        LocalDateTime registrationDate,
        List<RelationCount> relations,
        List<RelationCount> cascade,
        String cascadeWarning,
        List<String> renameWarnings) {

    public AdminCategoryResponse {
        relations = List.copyOf(relations);
        cascade = List.copyOf(cascade);
        renameWarnings = List.copyOf(renameWarnings);
    }

    /** Vista sin conteos ni avisos: lo que el historial (D5) necesita para comparar antes y después. */
    public static AdminCategoryResponse from(Category category) {
        return from(category, List.of(), List.of(), null, List.of());
    }

    public static AdminCategoryResponse from(Category category, List<RelationCount> relations,
            List<RelationCount> cascade, String cascadeWarning, List<String> renameWarnings) {
        Category parent = category.getParent();
        return new AdminCategoryResponse(
                category.getId(),
                category.getName(),
                category.getActive(),
                parent != null ? parent.getId() : null,
                parent != null ? parent.getName() : null,
                category.getRegistrationDate(),
                relations,
                cascade,
                cascadeWarning,
                renameWarnings);
    }
}