package com.comprasco.bakeprofit.metrics;

import java.time.LocalDate;

/**
 * Periodos del ranking de productos más buscados (HU-46, RF66, decisión D3): últimos 7, 30 o 90 días.
 * El día de hoy cuenta como el último de la ventana, en hora de Colombia.
 */
public enum SearchPeriod {

    DAYS_7(7),
    DAYS_30(30),
    DAYS_90(90);

    private final int days;

    SearchPeriod(int days) {
        this.days = days;
    }

    /** Cuántos días abarca la ventana, contando hoy. */
    public int days() {
        return days;
    }

    /** Primer día de la ventana: hoy y los {@code days - 1} días anteriores. */
    public LocalDate firstDay(LocalDate today) {
        return today.minusDays(days - 1L);
    }
}