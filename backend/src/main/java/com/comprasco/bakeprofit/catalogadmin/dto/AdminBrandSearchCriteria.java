package com.comprasco.bakeprofit.catalogadmin.dto;

import java.util.List;

import com.comprasco.bakeprofit.core.utils.SearchTerms;

/**
 * Filtros del listado de marcas del administrador (HT-26, D7).
 *
 * @param words  palabras del texto buscado; cada una debe estar en el nombre
 * @param active true solo activas, false solo inactivas, null todas
 */
public record AdminBrandSearchCriteria(List<String> words, Boolean active) {

    public AdminBrandSearchCriteria {
        words = List.copyOf(words);
    }

    public static AdminBrandSearchCriteria of(String text, Boolean active) {
        return new AdminBrandSearchCriteria(SearchTerms.words(text), active);
    }
}
