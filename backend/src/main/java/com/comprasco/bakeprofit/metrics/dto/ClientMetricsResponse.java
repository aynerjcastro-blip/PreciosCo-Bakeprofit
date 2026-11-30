package com.comprasco.bakeprofit.metrics.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import com.comprasco.bakeprofit.metrics.ActivityPeriod;

/**
 * Métricas de clientes activos (HU-45, RF65). Los días son de America/Bogota.
 *
 * @param period             periodo pedido
 * @param from               primer día del rango
 * @param to                 último día del rango (hoy)
 * @param generatedAt        cuándo se calculó
 * @param onlineNow          clientes con actividad en los últimos 5 minutos
 * @param averageDailyActive promedio de clientes activos por día en todo el rango
 * @param points             un punto por periodo, del más antiguo al más reciente
 */
public record ClientMetricsResponse(
        ActivityPeriod period,
        LocalDate from,
        LocalDate to,
        OffsetDateTime generatedAt,
        long onlineNow,
        double averageDailyActive,
        List<Point> points) {

    /**
     * @param start         primer día del periodo
     * @param end           último día del periodo (puede ser futuro si el periodo está en curso)
     * @param activeClients clientes distintos con actividad en el periodo
     * @param dailyAverage  promedio de clientes activos por día dentro del periodo
     */
    public record Point(LocalDate start, LocalDate end, long activeClients, double dailyAverage) {
    }
}