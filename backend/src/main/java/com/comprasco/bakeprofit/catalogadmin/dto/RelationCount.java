package com.comprasco.bakeprofit.catalogadmin.dto;

import java.util.List;

/**
 * Cuántas filas de otra tabla referencian a un registro del catálogo (HT-26, D4 y D6). Con el texto
 * ya en singular y plural, para que el mensaje del 409 y, más adelante, el detalle del panel (D6)
 * hablen igual.
 */
public record RelationCount(String singular, String plural, long total) {

    public boolean present() {
        return total > 0;
    }

    /** "1 precio", "120 precios". */
    public String describe() {
        return total + " " + (total == 1 ? singular : plural);
    }

    /** Solo las relaciones que existen: las que impiden eliminar. */
    public static List<RelationCount> blocking(List<RelationCount> all) {
        return all.stream().filter(RelationCount::present).toList();
    }
}
