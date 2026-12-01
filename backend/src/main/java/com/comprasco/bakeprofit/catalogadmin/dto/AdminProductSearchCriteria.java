package com.comprasco.bakeprofit.catalogadmin.dto;

import java.util.List;

import com.comprasco.bakeprofit.core.utils.SearchTerms;

/**
 * Filtros del listado de productos del administrador (HT-26, D7).
 *
 * @param words      palabras del texto buscado; cada una debe estar en el nombre
 * @param active     true solo activos, false solo inactivos, null todos
 * @param categoryId una categoría hoja, o una sección raíz para incluir todas sus hojas; null todas
 * @param brandId    id de la marca; null todas
 */
public record AdminProductSearchCriteria(List<String> words, Boolean active, Long categoryId, Long brandId) {

    public AdminProductSearchCriteria {
        words = List.copyOf(words);
    }

    public static AdminProductSearchCriteria of(String text, Boolean active, Long categoryId, Long brandId) {
        return new AdminProductSearchCriteria(SearchTerms.words(text), active, categoryId, brandId);
    }
}