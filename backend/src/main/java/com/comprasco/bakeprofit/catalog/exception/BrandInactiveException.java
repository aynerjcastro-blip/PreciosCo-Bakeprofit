package com.comprasco.bakeprofit.catalog.exception;

/**
 * Lanzada cuando se intenta asignar a un producto una marca desactivada desde el panel (HT-26, D3).
 * El handler la convierte en HTTP 409 CONFLICT.
 */
public class BrandInactiveException extends RuntimeException {

    public BrandInactiveException(String name) {
        super("La marca '" + name + "' está desactivada: actívala antes de asignarla a un producto.");
    }
}
