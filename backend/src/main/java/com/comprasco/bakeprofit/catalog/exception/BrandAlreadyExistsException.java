package com.comprasco.bakeprofit.catalog.exception;

/**
 * Lanzada cuando ya existe una marca con ese nombre, sin distinguir tildes ni mayúsculas
 * ("Alquería" y "ALQUERIA" son la misma). El handler la convierte en HTTP 409 CONFLICT.
 */
public class BrandAlreadyExistsException extends RuntimeException {

    public BrandAlreadyExistsException(String name) {
        super("Ya existe una marca con el nombre: " + name + " (no se distinguen tildes ni mayúsculas)");
    }
}
