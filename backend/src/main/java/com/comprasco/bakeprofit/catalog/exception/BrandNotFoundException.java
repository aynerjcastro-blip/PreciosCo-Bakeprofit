package com.comprasco.bakeprofit.catalog.exception;

/** Lanzada cuando se consulta o modifica una marca cuyo id no existe. El handler la convierte en HTTP 404. */
public class BrandNotFoundException extends RuntimeException {

    public BrandNotFoundException(Long id) {
        super("No existe una marca con id: " + id);
    }
}
