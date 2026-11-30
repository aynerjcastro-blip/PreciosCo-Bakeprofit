package com.comprasco.bakeprofit.metrics.dto;

/**
 * Una fila de un ranking de productos (HU-46, RF66).
 *
 * @param position  posición en el ranking, desde 1
 * @param productId id del producto
 * @param name      nombre del producto
 * @param brand     marca; null si el producto no tiene marca
 * @param category  categoría (hoja) del producto
 * @param count     conteo que ordena el ranking (seguimientos o búsquedas)
 */
public record RankedProduct(
        int position,
        Long productId,
        String name,
        String brand,
        String category,
        long count) {
}