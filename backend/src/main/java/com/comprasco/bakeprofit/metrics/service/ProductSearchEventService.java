package com.comprasco.bakeprofit.metrics.service;

import java.time.Clock;
import java.time.OffsetDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.comprasco.bakeprofit.metrics.repository.ProductSearchEventRepository;

/**
 * Registra las búsquedas atribuidas a un producto (HU-46, RF66, decisión D1).
 *
 * <p>Una búsqueda cuenta para un producto cuando el cliente lo abre desde los resultados. Anotarla
 * nunca debe romper la navegación del cliente: cualquier fallo se escribe en el log y se ignora.
 */
@Service
public class ProductSearchEventService {

    private static final Logger log = LoggerFactory.getLogger(ProductSearchEventService.class);

    private final ProductSearchEventRepository repository;
    private final Clock clock;

    public ProductSearchEventService(ProductSearchEventRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /**
     * Anota que un cliente abrió {@code productId} desde los resultados de una búsqueda. Ignora ids
     * inválidos y productos inexistentes o inactivos.
     */
    public void record(Long productId) {
        if (productId == null || productId <= 0) {
            return;
        }
        try {
            repository.insertIfActiveProduct(productId, OffsetDateTime.now(clock));
        } catch (RuntimeException ex) {
            log.warn("No se pudo registrar la búsqueda del producto id={}", productId, ex);
        }
    }
}