package com.comprasco.bakeprofit.metrics.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.metrics.SearchPeriod;
import com.comprasco.bakeprofit.metrics.dto.ProductRankingsResponse;
import com.comprasco.bakeprofit.metrics.dto.RankedProduct;
import com.comprasco.bakeprofit.metrics.repository.ProductRankingsRepository;

/**
 * Rankings de productos para el administrador (HU-46, RF66).
 *
 * <p>Más seguidos (D2): cuenta todo seguimiento de un cliente activo, aunque tenga el aviso pausado o
 * bloqueado por el plan. Se excluyen cuentas desactivadas o eliminadas y productos inactivos. Es el
 * conteo vigente, sin periodo.
 *
 * <p>Más buscados (D1 y D3): búsquedas atribuidas a un producto en los últimos 7, 30 o 90 días, con el
 * día de hoy como el último, en hora de Colombia.
 *
 * <p>Tamaño del Top (D3): 10 por defecto; se ajusta entre 1 y {@link #MAX_TOP}.
 */
@Service
public class ProductRankingsService {

    /** Los días se cuentan en hora de Colombia, no en UTC. */
    static final ZoneId RANKINGS_ZONE = ZoneId.of("America/Bogota");

    /** Tamaño del ranking por defecto. */
    static final int DEFAULT_TOP = 10;

    /** Tamaño máximo del ranking. */
    static final int MAX_TOP = 50;

    private final ProductRankingsRepository repository;
    private final Clock clock;

    public ProductRankingsService(ProductRankingsRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ProductRankingsResponse rankings(SearchPeriod period, int limit) {
        int top = Math.max(1, Math.min(limit, MAX_TOP));

        LocalDate today = LocalDate.now(clock.withZone(RANKINGS_ZONE));
        LocalDate first = period.firstDay(today);
        OffsetDateTime since = first.atStartOfDay(RANKINGS_ZONE).toOffsetDateTime();

        List<RankedProduct> mostFollowed = toRanking(repository.findMostFollowed(top));
        List<RankedProduct> mostSearched = toRanking(repository.findMostSearched(since, top));

        return new ProductRankingsResponse(OffsetDateTime.now(clock), period, first, today, top,
                mostFollowed, mostSearched);
    }

    private static List<RankedProduct> toRanking(List<ProductRankingsRepository.Row> rows) {
        List<RankedProduct> ranking = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            ProductRankingsRepository.Row row = rows.get(i);
            ranking.add(new RankedProduct(i + 1, row.getId(), row.getName(), row.getBrand(),
                    row.getCategory(), row.getTotal()));
        }
        return ranking;
    }
}