package com.comprasco.bakeprofit.catalogadmin.dto;

import java.util.List;

import com.comprasco.bakeprofit.core.utils.SearchTerms;

/**
 * Filtros del listado de tiendas del administrador (HT-26, D7).
 *
 * @param words     palabras del texto buscado; cada una debe estar en el nombre
 * @param active    true solo activas, false solo inactivas, null todas
 * @param sectionId id de la sección raíz de la tienda; null todas las secciones
 */
public record AdminStoreSearchCriteria(List<String> words, Boolean active, Long sectionId) {

    public AdminStoreSearchCriteria {
        words = List.copyOf(words);
    }

    public static AdminStoreSearchCriteria of(String text, Boolean active, Long sectionId) {
        return new AdminStoreSearchCriteria(SearchTerms.words(text), active, sectionId);
    }
}