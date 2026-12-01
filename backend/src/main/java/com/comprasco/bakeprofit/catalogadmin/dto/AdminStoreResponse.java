package com.comprasco.bakeprofit.catalogadmin.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.comprasco.bakeprofit.store.entity.Store;

/**
 * Tienda tal como la ve el administrador en el panel (HT-26, RF67). A diferencia de la respuesta
 * pública, trae el estado, el id de su sección y la fecha de registro, que el formulario de edición
 * necesita, y en el detalle (D6) los conteos de sus relaciones y los avisos.
 *
 * @param relations      lo que referencia a la tienda: precios, calificaciones, objetivos de scraping, etc.
 * @param renameWarnings avisos antes de renombrarla (objetivos de scraping que la buscan por nombre); no bloquean
 */
public record AdminStoreResponse(
        Long id,
        String name,
        Boolean active,
        Long categoryId,
        String categoryName,
        LocalDateTime registrationDate,
        List<RelationCount> relations,
        List<String> renameWarnings) {

    public AdminStoreResponse {
        relations = List.copyOf(relations);
        renameWarnings = List.copyOf(renameWarnings);
    }

    /** Vista sin conteos ni avisos: lo que el historial (D5) necesita para comparar antes y después. */
    public static AdminStoreResponse from(Store store) {
        return from(store, List.of(), List.of());
    }

    public static AdminStoreResponse from(Store store, List<RelationCount> relations, List<String> renameWarnings) {
        return new AdminStoreResponse(
                store.getId(),
                store.getName(),
                store.getActive(),
                store.getCategory().getId(),
                store.getCategory().getName(),
                store.getRegistrationDate(),
                relations,
                renameWarnings);
    }
}