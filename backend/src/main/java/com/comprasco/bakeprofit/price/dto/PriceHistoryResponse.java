package com.comprasco.bakeprofit.price.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Historial de precios de un producto por tienda para el administrador (HT-27, RF44, RF68).
 *
 * @param from             primer día del rango (null = todo el historial)
 * @param to               último día del rango (hoy)
 * @param gapThresholdHours horas sin ver el precio a partir de las cuales la serie se corta
 * @param stores           una serie por tienda, ordenadas por nombre; vacía si no hay precios
 */
public record PriceHistoryResponse(
        Long productId,
        String productName,
        String brand,
        String unit,
        String category,
        LocalDate from,
        LocalDate to,
        long gapThresholdHours,
        List<StoreSeries> stores) {

    /**
     * Serie de una tienda.
     *
     * @param active  si la tienda sigue activa (una inactiva conserva su historial)
     * @param periods periodos de precio en orden cronológico
     */
    public record StoreSeries(Long storeId, String storeName, boolean active, List<Period> periods) {
    }

    /**
     * Un periodo de precio.
     *
     * @param from            desde cuándo estuvo vigente (fecha de registro)
     * @param lastSeen        última vez que la fuente confirmó ese precio
     * @param source          fuente del precio (RN-01)
     * @param continuesToNext true si el siguiente periodo de la tienda empieza sin un hueco mayor
     *                        al umbral: la gráfica une ambos tramos; false = se corta la línea
     */
    public record Period(Long priceId, BigDecimal value, LocalDateTime from, LocalDateTime lastSeen,
            String source, String productUrl, boolean continuesToNext) {
    }
}
