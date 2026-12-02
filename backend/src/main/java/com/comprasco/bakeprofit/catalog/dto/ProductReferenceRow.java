package com.comprasco.bakeprofit.catalog.dto;

/** Referencia del fabricante de un producto, tal como se guardó (repuestos, ADR-01). */
public record ProductReferenceRow(Long productId, String manufacturerRef) {
}
