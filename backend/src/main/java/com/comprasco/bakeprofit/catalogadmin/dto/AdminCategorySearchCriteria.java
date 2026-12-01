package com.comprasco.bakeprofit.catalogadmin.dto;

import java.util.List;

import com.comprasco.bakeprofit.core.utils.SearchTerms;

/**
 * Filtros del listado de categorías del administrador (HT-26, D7).
 *
 * @param words  palabras del texto buscado; cada una debe estar en el nombre
 * @param active true solo activas, false solo inactivas, null todas
 * @param level  ROOT solo secciones raíz, LEAF solo categorías hoja, null ambos niveles
 */
public record AdminCategorySearchCriteria(List<String> words, Boolean active, CategoryLevel level) {

    public AdminCategorySearchCriteria {
        words = List.copyOf(words);
    }

    public static AdminCategorySearchCriteria of(String text, Boolean active, CategoryLevel level) {
        return new AdminCategorySearchCriteria(SearchTerms.words(text), active, level);
    }
}