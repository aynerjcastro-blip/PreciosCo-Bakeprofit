package com.comprasco.bakeprofit.catalogadmin.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Cuántas filas de otra tabla referencian a un registro del catálogo (HT-26, D4 y D6). Con el texto
 * ya en singular y plural, para que el mensaje del 409 y el detalle del panel (D6) hablen igual. En
 * el JSON sale también {@code description}, ya redactada ("1 precio", "120 precios").
 */
public record RelationCount(String singular, String plural, long total) {

    /** Etiqueta de los objetivos de scraping: D6 la usa para avisar al renombrar una tienda. */
    public static final String SCRAPE_TARGET = "objetivo de scraping";
    public static final String SCRAPE_TARGETS = "objetivos de scraping";

    public boolean present() {
        return total > 0;
    }

    /** "1 precio", "120 precios". */
    @JsonProperty("description")
    public String describe() {
        return total + " " + (total == 1 ? singular : plural);
    }

    /** Solo las relaciones que existen: las que impiden eliminar. */
    public static List<RelationCount> blocking(List<RelationCount> all) {
        return all.stream().filter(RelationCount::present).toList();
    }

    /** Total de la relación con ese singular; 0 si la lista no la trae. */
    public static long totalOf(List<RelationCount> all, String singular) {
        return all.stream()
                .filter(relation -> relation.singular().equals(singular))
                .mapToLong(RelationCount::total)
                .sum();
    }
}