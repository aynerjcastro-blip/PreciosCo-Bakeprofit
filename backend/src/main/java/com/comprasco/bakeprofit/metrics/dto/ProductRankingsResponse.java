package com.comprasco.bakeprofit.metrics.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Rankings de productos para el administrador (HU-46, RF66).
 *
 * @param generatedAt cuándo se calculó
 * @param mostFollowed productos más seguidos, de mayor a menor conteo
 */
public record ProductRankingsResponse(
        OffsetDateTime generatedAt,
        List<RankedProduct> mostFollowed) {
}