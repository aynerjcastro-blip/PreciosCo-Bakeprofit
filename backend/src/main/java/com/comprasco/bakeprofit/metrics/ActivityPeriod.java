package com.comprasco.bakeprofit.metrics;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/**
 * Periodos de las métricas de clientes activos (HU-45, RF65): día (últimos 30), semana (últimas 12,
 * de lunes a domingo) y mes (últimos 12, meses calendario).
 */
public enum ActivityPeriod {

    DAY("day", 30),
    WEEK("week", 12),
    MONTH("month", 12);

    private final String sqlUnit;
    private final int buckets;

    ActivityPeriod(String sqlUnit, int buckets) {
        this.sqlUnit = sqlUnit;
        this.buckets = buckets;
    }

    /** Unidad para {@code date_trunc} de PostgreSQL. */
    public String sqlUnit() {
        return sqlUnit;
    }

    /** Cuántos periodos se muestran. */
    public int buckets() {
        return buckets;
    }

    /** Primer día del periodo más antiguo que se muestra, contando el periodo en curso como el último. */
    public LocalDate firstBucketStart(LocalDate today) {
        return switch (this) {
            case DAY -> today.minusDays(buckets - 1L);
            case WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(buckets - 1L);
            case MONTH -> today.withDayOfMonth(1).minusMonths(buckets - 1L);
        };
    }

    /** Primer día del periodo siguiente al que empieza en {@code start}. */
    public LocalDate nextBucketStart(LocalDate start) {
        return switch (this) {
            case DAY -> start.plusDays(1);
            case WEEK -> start.plusWeeks(1);
            case MONTH -> start.plusMonths(1);
        };
    }
}