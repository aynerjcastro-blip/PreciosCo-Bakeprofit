package com.comprasco.bakeprofit.catalog.exception;

/**
 * Lanzada cuando se intenta eliminar una marca que todavía tiene productos (HT-26, D4, RF43).
 * El handler la convierte en HTTP 409 CONFLICT.
 */
public class BrandInUseException extends RuntimeException {

    /** Con el conteo de productos, calculado antes de borrar. */
    public BrandInUseException(String name, long productCount) {
        super("No se puede eliminar la marca '%s': tiene %d %s. Desactívala en su lugar."
                .formatted(name, productCount, productCount == 1 ? "producto" : "productos"));
    }

    /** Sin conteo: la llave foránea de la base fue la que detuvo el borrado. */
    public BrandInUseException(String name) {
        super("No se puede eliminar la marca '%s': tiene productos asociados. Desactívala en su lugar."
                .formatted(name));
    }
}
