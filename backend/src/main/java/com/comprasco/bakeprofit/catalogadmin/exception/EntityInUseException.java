package com.comprasco.bakeprofit.catalogadmin.exception;

import java.util.List;

import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;

/**
 * Lanzada cuando se intenta eliminar una categoría, tienda o producto que todavía tiene relaciones
 * (HT-26, D4, RF43 y RF67). El handler la convierte en HTTP 409 CONFLICT. Las marcas tienen la suya,
 * {@code BrandInUseException}, de D3.
 */
public class EntityInUseException extends RuntimeException {

    /** Qué se intentó eliminar; trae el artículo y el verbo de la sugerencia para que el mensaje concuerde. */
    public enum Kind {
        CATEGORY("la categoría", "Desactívala"),
        STORE("la tienda", "Desactívala"),
        PRODUCT("el producto", "Desactívalo");

        private final String label;
        private final String advice;

        Kind(String label, String advice) {
            this.label = label;
            this.advice = advice;
        }
    }

    private final transient List<RelationCount> blockers;

    /** Con el detalle de qué la bloquea y cuántas son, calculado antes de borrar. */
    public EntityInUseException(Kind kind, String name, List<RelationCount> blockers) {
        super("No se puede eliminar %s '%s': tiene %s. %s en su lugar."
                .formatted(kind.label, name, enumerate(blockers), kind.advice));
        this.blockers = List.copyOf(blockers);
    }

    /** Sin conteo: la llave foránea de la base fue la que detuvo el borrado. */
    public EntityInUseException(Kind kind, String name) {
        super("No se puede eliminar %s '%s': tiene registros asociados. %s en su lugar."
                .formatted(kind.label, name, kind.advice));
        this.blockers = List.of();
    }

    public List<RelationCount> getBlockers() {
        return blockers;
    }

    /** "120 precios, 3 objetivos de scraping y 1 calificación". */
    static String enumerate(List<RelationCount> blockers) {
        List<String> parts = blockers.stream().map(RelationCount::describe).toList();
        if (parts.size() <= 1) {
            return String.join("", parts);
        }
        return String.join(", ", parts.subList(0, parts.size() - 1)) + " y " + parts.get(parts.size() - 1);
    }
}
