package com.comprasco.bakeprofit.ai.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Evento final ({@code done}) del stream del asistente de repuestos. Lleva las piezas que el
 * backend encontró y ordenó, con el precio de cada tienda, para que el frontend las muestre en
 * una tarjeta.
 *
 * @param queriesUsed  consultas usadas este mes (después de esta)
 * @param queriesLimit límite mensual (0 = ilimitado / PREMIUM)
 * @param plan         "FREE" o "PREMIUM"
 * @param disclaimer   aviso de compatibilidad que el backend agregó al final (DP-20)
 * @param part         pieza entendida; null si se preguntó
 * @param vehicle      vehículo entendido ("Chevrolet Spark GT 2015"); null si no lo dio
 * @param reference    referencia que escribió el usuario; null si no dio
 * @param options      piezas encontradas, de la más adecuada a la menos (vacío si no hay o se preguntó)
 */
public record AiPartsResponse(
        int queriesUsed,
        int queriesLimit,
        String plan,
        String disclaimer,
        String part,
        String vehicle,
        String reference,
        List<Option> options) {

    /**
     * @param referenceMatch tiene la referencia que escribió el usuario
     * @param vehicleMatch   el nombre de la tienda menciona el vehículo (no es una verificación)
     * @param offers         precio en cada tienda, del más barato al más caro
     */
    public record Option(Long productId, String name, String brand, String reference, boolean referenceMatch,
            boolean vehicleMatch, List<Offer> offers) {
    }

    public record Offer(String store, BigDecimal price, String url) {
    }
}
