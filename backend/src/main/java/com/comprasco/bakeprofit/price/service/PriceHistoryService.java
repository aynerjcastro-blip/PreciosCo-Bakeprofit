package com.comprasco.bakeprofit.price.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.catalog.exception.InvalidSearchFilterException;
import com.comprasco.bakeprofit.catalog.exception.ProductNotFoundException;
import com.comprasco.bakeprofit.catalog.repository.ProductRepository;
import com.comprasco.bakeprofit.price.dto.PriceHistoryResponse;
import com.comprasco.bakeprofit.price.dto.PriceHistoryResponse.Period;
import com.comprasco.bakeprofit.price.dto.PriceHistoryResponse.StoreSeries;
import com.comprasco.bakeprofit.price.dto.PriceHistoryRow;
import com.comprasco.bakeprofit.price.repository.PriceRepository;

/**
 * Series históricas de precios por producto y tienda (HT-27, RF44, RF68).
 *
 * <p>
 * {@code prices} ya guarda el historial como periodos: un valor vigente desde su fecha de registro
 * hasta la última vez que se vio. Este servicio los agrupa por tienda y marca dónde hay un hueco:
 * si entre el final de un periodo y el inicio del siguiente pasaron más horas que el umbral, la
 * tienda no se observó en ese tiempo y la gráfica corta la línea en lugar de inventar el precio.
 * </p>
 */
@Service
public class PriceHistoryService {

    /** Rango máximo que se puede pedir en días (unos 10 años). */
    public static final int MAX_DAYS = 3650;
    /** Sin rango: desde esta fecha (antes de cualquier precio registrado). */
    private static final LocalDateTime BEGINNING = LocalDateTime.of(2000, 1, 1, 0, 0);

    private final ProductRepository productRepository;
    private final PriceRepository priceRepository;
    private final Clock clock;
    private final Duration gapThreshold;

    public PriceHistoryService(ProductRepository productRepository, PriceRepository priceRepository, Clock clock,
            @Value("${app.price-history.gap-threshold:P3D}") Duration gapThreshold) {
        this.productRepository = productRepository;
        this.priceRepository = priceRepository;
        this.clock = clock;
        this.gapThreshold = gapThreshold;
    }

    /**
     * @param productId producto
     * @param days      últimos N días (incluido hoy); null = todo el historial
     * @throws ProductNotFoundException si el producto no existe (404)
     * @throws InvalidSearchFilterException si days no está entre 1 y {@value #MAX_DAYS} (400)
     */
    @Transactional(readOnly = true)
    public PriceHistoryResponse history(Long productId, Integer days) {
        if (days != null && (days < 1 || days > MAX_DAYS)) {
            throw new InvalidSearchFilterException("El rango debe estar entre 1 y " + MAX_DAYS + " días");
        }
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException("Producto no encontrado con id: " + productId));

        LocalDate today = LocalDate.now(clock);
        LocalDate from = days == null ? null : today.minusDays(days - 1L);
        LocalDateTime since = from == null ? BEGINNING : from.atStartOfDay();

        List<StoreSeries> stores = group(priceRepository.findHistoryByProductId(productId, since), gapThreshold);

        return new PriceHistoryResponse(
                product.getId(),
                product.getName(),
                product.getBrand() == null ? null : product.getBrand().getName(),
                product.getUnit(),
                product.getCategory() == null ? null : product.getCategory().getName(),
                from,
                today,
                gapThreshold.toHours(),
                stores);
    }

    /** Agrupa los periodos por tienda (las filas ya vienen ordenadas) y marca los huecos. */
    static List<StoreSeries> group(List<PriceHistoryRow> rows, Duration gapThreshold) {
        Map<Long, List<PriceHistoryRow>> byStore = new LinkedHashMap<>();
        for (PriceHistoryRow row : rows) {
            byStore.computeIfAbsent(row.storeId(), id -> new ArrayList<>()).add(row);
        }

        List<StoreSeries> series = new ArrayList<>();
        for (List<PriceHistoryRow> storeRows : byStore.values()) {
            List<Period> periods = new ArrayList<>(storeRows.size());
            for (int i = 0; i < storeRows.size(); i++) {
                PriceHistoryRow row = storeRows.get(i);
                PriceHistoryRow next = i + 1 < storeRows.size() ? storeRows.get(i + 1) : null;
                boolean continues = next != null
                        && !Duration.between(row.lastSeenAt(), next.registrationDate()).minus(gapThreshold).isPositive();
                periods.add(new Period(row.priceId(), row.value(), row.registrationDate(), row.lastSeenAt(),
                        row.source(), row.productUrl(), continues));
            }
            PriceHistoryRow first = storeRows.getFirst();
            series.add(new StoreSeries(first.storeId(), first.storeName(), Boolean.TRUE.equals(first.storeActive()),
                    periods));
        }
        return series;
    }
}
