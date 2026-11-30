package com.comprasco.bakeprofit.metrics.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.metrics.dto.ProductRankingsResponse;
import com.comprasco.bakeprofit.metrics.dto.RankedProduct;
import com.comprasco.bakeprofit.metrics.repository.ProductRankingsRepository;

/**
 * Rankings de productos para el administrador (HU-46, RF66).
 *
 * <p>Más seguidos (D2): cuenta todo seguimiento de un cliente activo, aunque tenga el aviso pausado o
 * bloqueado por el plan. Se excluyen cuentas desactivadas o eliminadas y productos inactivos. Es el
 * conteo vigente, sin periodo.
 */
@Service
public class ProductRankingsService {

    /** Tamaño del ranking por defecto (D3). */
    static final int TOP_SIZE = 10;

    private final ProductRankingsRepository repository;
    private final Clock clock;

    public ProductRankingsService(ProductRankingsRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ProductRankingsResponse rankings() {
        List<ProductRankingsRepository.Row> rows = repository.findMostFollowed(TOP_SIZE);

        List<RankedProduct> mostFollowed = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            ProductRankingsRepository.Row row = rows.get(i);
            mostFollowed.add(new RankedProduct(i + 1, row.getId(), row.getName(), row.getBrand(),
                    row.getCategory(), row.getTotal()));
        }
        return new ProductRankingsResponse(OffsetDateTime.now(clock), mostFollowed);
    }
}