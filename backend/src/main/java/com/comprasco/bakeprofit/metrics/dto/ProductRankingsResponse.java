package com.comprasco.bakeprofit.metrics.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import com.comprasco.bakeprofit.metrics.SearchPeriod;

/**
 * Rankings de productos para el administrador (HU-46, RF66). Los días son de America/Bogota.
 *
 * @param generatedAt  cuándo se calculó
 * @param period       periodo del ranking de búsquedas; no afecta a los seguidos
 * @param from         primer día de la ventana de búsquedas
 * @param to           último día de la ventana de búsquedas (hoy)
 * @param limit        tamaño del Top pedido (ya ajustado al rango permitido)
 * @param mostFollowed productos más seguidos (conteo vigente), de mayor a menor
 * @param mostSearched productos más buscados en el periodo, de mayor a menor
 */
public record ProductRankingsResponse(
        OffsetDateTime generatedAt,
        SearchPeriod period,
        LocalDate from,
        LocalDate to,
        int limit,
        List<RankedProduct> mostFollowed,
        List<RankedProduct> mostSearched) {
}