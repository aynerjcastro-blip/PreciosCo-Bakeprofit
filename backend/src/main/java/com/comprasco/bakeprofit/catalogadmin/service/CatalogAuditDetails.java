package com.comprasco.bakeprofit.catalogadmin.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;

/**
 * Arma el texto de detalle de una línea del historial (HT-26, D5): solo los campos que cambiaron, con
 * su valor anterior y el nuevo («Diana» → «Dianita»), y el conteo de lo afectado en una cascada.
 * {@link #build()} devuelve null si no hubo nada que anotar.
 */
final class CatalogAuditDetails {

    static final int MAX_LENGTH = 2000;
    private static final String EMPTY = "(vacío)";

    private final List<String> parts = new ArrayList<>();

    private CatalogAuditDetails() {
    }

    static CatalogAuditDetails create() {
        return new CatalogAuditDetails();
    }

    /** Anota el campo solo si cambió. Un texto vacío cuenta como sin valor; 1000 y 1000.00 son iguales. */
    CatalogAuditDetails change(String field, Object before, Object after) {
        Object from = normalize(before);
        Object to = normalize(after);
        if (!same(from, to)) {
            parts.add(field + ": " + show(from) + " → " + show(to));
        }
        return this;
    }

    /** Lo que una raíz arrastra al activarse o desactivarse: solo lo que existe. */
    CatalogAuditDetails cascade(List<RelationCount> affected) {
        List<String> items = RelationCount.blocking(affected).stream().map(RelationCount::describe).toList();
        if (!items.isEmpty()) {
            parts.add("En cascada: " + join(items));
        }
        return this;
    }

    String build() {
        if (parts.isEmpty()) {
            return null;
        }
        String text = String.join("; ", parts);
        return text.length() <= MAX_LENGTH ? text : text.substring(0, MAX_LENGTH - 1) + "…";
    }

    private static Object normalize(Object value) {
        if (value instanceof String text && text.isBlank()) {
            return null;
        }
        return value;
    }

    private static boolean same(Object a, Object b) {
        if (a instanceof BigDecimal x && b instanceof BigDecimal y) {
            return x.compareTo(y) == 0;
        }
        return Objects.equals(a, b);
    }

    private static String show(Object value) {
        if (value == null) {
            return EMPTY;
        }
        if (value instanceof BigDecimal number) {
            return "«" + number.stripTrailingZeros().toPlainString() + "»";
        }
        return "«" + value + "»";
    }

    /** "a", "a y b", "a, b y c". */
    private static String join(List<String> items) {
        if (items.size() == 1) {
            return items.get(0);
        }
        return String.join(", ", items.subList(0, items.size() - 1)) + " y " + items.get(items.size() - 1);
    }
}