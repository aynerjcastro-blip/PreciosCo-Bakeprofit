package com.comprasco.bakeprofit.auth.dto;

import java.util.List;

import com.comprasco.bakeprofit.auth.entity.Plan;
import com.comprasco.bakeprofit.core.utils.SearchTerms;

/**
 * Filtros del listado de clientes del administrador (HU-44, RF40).
 *
 * @param words  palabras del texto buscado; cada una debe estar en el nombre o en el correo
 * @param active true solo activos, false solo inactivos, null todos
 * @param plan   plan de la cuenta, o null para todos
 */
public record AdminUserSearchCriteria(List<String> words, Boolean active, Plan plan) {

    public AdminUserSearchCriteria {
        words = List.copyOf(words);
    }

    public static AdminUserSearchCriteria of(String text, Boolean active, Plan plan) {
        return new AdminUserSearchCriteria(SearchTerms.words(text), active, plan);
    }
}