package com.comprasco.bakeprofit.metrics.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.metrics.ActivityPeriod;
import com.comprasco.bakeprofit.metrics.dto.ClientMetricsResponse;
import com.comprasco.bakeprofit.metrics.dto.ClientMetricsResponse.Point;
import com.comprasco.bakeprofit.metrics.repository.ClientMetricsRepository;

/**
 * Métricas de clientes activos para el administrador (HU-45, RF65).
 *
 * <p>Definición acordada: cliente activo = cuenta USER, activa y no eliminada, con al menos una petición
 * autenticada. «En línea ahora» = actividad en los últimos 5 minutos. Los días se cuentan en hora de
 * Colombia. Antes del despliegue no hay historia: esos días cuentan como cero.
 */
@Service
public class ClientMetricsService {

    static final ZoneId METRICS_ZONE = ZoneId.of("America/Bogota");

    /** Ventana de «en línea ahora». */
    static final Duration ONLINE_WINDOW = Duration.ofMinutes(5);

    private final ClientMetricsRepository repository;
    private final Clock clock;

    public ClientMetricsService(ClientMetricsRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ClientMetricsResponse clientMetrics(ActivityPeriod period) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        LocalDate today = LocalDate.now(clock.withZone(METRICS_ZONE));
        LocalDate first = period.firstBucketStart(today);

        Map<LocalDate, Long> daily = toMap(repository.findDailyActive(first, today));
        // Por día, los distintos son los mismos que los del conteo diario
        Map<LocalDate, Long> distinct = period == ActivityPeriod.DAY
                ? daily
                : toMap(repository.findDistinctActive(period.sqlUnit(), first, today));

        List<Point> points = new ArrayList<>(period.buckets());
        long totalClientDays = 0;
        LocalDate start = first;
        for (int i = 0; i < period.buckets(); i++) {
            LocalDate next = period.nextBucketStart(start);
            LocalDate end = next.minusDays(1);
            // El periodo en curso solo promedia los días que ya pasaron
            LocalDate lastDay = end.isAfter(today) ? today : end;

            long clientDays = 0;
            for (LocalDate day = start; !day.isAfter(lastDay); day = day.plusDays(1)) {
                clientDays += daily.getOrDefault(day, 0L);
            }
            long days = ChronoUnit.DAYS.between(start, lastDay) + 1;

            points.add(new Point(start, end, distinct.getOrDefault(start, 0L), round2((double) clientDays / days)));
            totalClientDays += clientDays;
            start = next;
        }

        long totalDays = ChronoUnit.DAYS.between(first, today) + 1;
        long onlineNow = repository.countOnlineSince(now.minus(ONLINE_WINDOW));

        return new ClientMetricsResponse(period, first, today, now, onlineNow,
                round2((double) totalClientDays / totalDays), points);
    }

    private static Map<LocalDate, Long> toMap(List<ClientMetricsRepository.Row> rows) {
        Map<LocalDate, Long> result = new HashMap<>();
        for (ClientMetricsRepository.Row row : rows) {
            result.put(LocalDate.parse(row.getBucket()), row.getClients());
        }
        return result;
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}