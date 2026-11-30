package com.comprasco.bakeprofit.metrics.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.comprasco.bakeprofit.metrics.ActivityPeriod;
import com.comprasco.bakeprofit.metrics.dto.ClientMetricsResponse;
import com.comprasco.bakeprofit.metrics.dto.ClientMetricsResponse.Point;
import com.comprasco.bakeprofit.metrics.repository.ClientMetricsRepository;

/** Métricas de clientes activos (HU-45, RF65). Hoy es domingo 29-nov-2026 en Colombia. */
@ExtendWith(MockitoExtension.class)
class ClientMetricsServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-29T15:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 29);

    @Mock
    private ClientMetricsRepository repository;

    private ClientMetricsService service;

    @BeforeEach
    void setUp() {
        service = new ClientMetricsService(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static ClientMetricsRepository.Row row(String bucket, long clients) {
        return new ClientMetricsRepository.Row() {
            @Override
            public String getBucket() {
                return bucket;
            }

            @Override
            public Long getClients() {
                return clients;
            }
        };
    }

    @Test
    void porDia_treintaPuntosHastaHoy() {
        when(repository.findDailyActive(LocalDate.of(2026, 10, 31), TODAY))
                .thenReturn(List.of(row("2026-11-28", 2), row("2026-11-29", 4)));

        ClientMetricsResponse result = service.clientMetrics(ActivityPeriod.DAY);

        assertThat(result.points()).hasSize(30);
        assertThat(result.from()).isEqualTo(LocalDate.of(2026, 10, 31));
        assertThat(result.to()).isEqualTo(TODAY);
        Point today = result.points().get(29);
        assertThat(today.start()).isEqualTo(TODAY);
        assertThat(today.end()).isEqualTo(TODAY);
        assertThat(today.activeClients()).isEqualTo(4);
        assertThat(today.dailyAverage()).isEqualTo(4.0);
        assertThat(result.points().get(28).activeClients()).isEqualTo(2);
        assertThat(result.points().get(0).activeClients()).isZero();
        // (2 + 4) clientes-día entre 30 días
        assertThat(result.averageDailyActive()).isEqualTo(0.2);
    }

    @Test
    void porSemana_doceSemanasDeLunesADomingo() {
        LocalDate firstMonday = LocalDate.of(2026, 9, 7);
        when(repository.findDailyActive(firstMonday, TODAY)).thenReturn(
                List.of(row("2026-11-23", 1), row("2026-11-24", 2), row("2026-11-29", 3)));
        when(repository.findDistinctActive("week", firstMonday, TODAY))
                .thenReturn(List.of(row("2026-11-23", 4)));

        ClientMetricsResponse result = service.clientMetrics(ActivityPeriod.WEEK);

        assertThat(result.points()).hasSize(12);
        assertThat(result.points().get(0).start()).isEqualTo(firstMonday);
        Point current = result.points().get(11);
        assertThat(current.start()).isEqualTo(LocalDate.of(2026, 11, 23));
        assertThat(current.end()).isEqualTo(TODAY);
        // 4 clientes distintos en la semana; (1 + 2 + 3) clientes-día entre 7 días
        assertThat(current.activeClients()).isEqualTo(4);
        assertThat(current.dailyAverage()).isEqualTo(0.86);
        assertThat(result.points().get(10).activeClients()).isZero();
        // 6 clientes-día entre 84 días
        assertThat(result.averageDailyActive()).isEqualTo(0.07);
    }

    @Test
    void porMes_elMesEnCursoSoloPromediaLosDiasTranscurridos() {
        LocalDate firstMonth = LocalDate.of(2025, 12, 1);
        when(repository.findDailyActive(firstMonth, TODAY))
                .thenReturn(List.of(row("2026-11-01", 10), row("2026-11-29", 19)));
        when(repository.findDistinctActive("month", firstMonth, TODAY))
                .thenReturn(List.of(row("2026-11-01", 12)));

        ClientMetricsResponse result = service.clientMetrics(ActivityPeriod.MONTH);

        assertThat(result.points()).hasSize(12);
        assertThat(result.points().get(0).start()).isEqualTo(firstMonth);
        Point current = result.points().get(11);
        assertThat(current.start()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(current.end()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(current.activeClients()).isEqualTo(12);
        // 29 clientes-día entre los 29 días que van de noviembre (no entre 30)
        assertThat(current.dailyAverage()).isEqualTo(1.0);
    }

    @Test
    void sinActividad_todoEnCero() {
        ClientMetricsResponse result = service.clientMetrics(ActivityPeriod.WEEK);

        assertThat(result.points()).allSatisfy(point -> {
            assertThat(point.activeClients()).isZero();
            assertThat(point.dailyAverage()).isZero();
        });
        assertThat(result.averageDailyActive()).isZero();
        assertThat(result.onlineNow()).isZero();
    }

    @Test
    void enLineaAhora_cuentaLosUltimosCincoMinutos() {
        when(repository.countOnlineSince(OffsetDateTime.parse("2026-11-29T14:55:00Z"))).thenReturn(3L);

        ClientMetricsResponse result = service.clientMetrics(ActivityPeriod.DAY);

        assertThat(result.onlineNow()).isEqualTo(3);
        assertThat(result.generatedAt()).isEqualTo(OffsetDateTime.parse("2026-11-29T15:00:00Z"));
        verify(repository).countOnlineSince(OffsetDateTime.parse("2026-11-29T14:55:00Z"));
    }

    @Test
    void elDiaSeCuentaEnHoraDeColombia() {
        // 2026-11-30 03:00 UTC sigue siendo 29-nov a las 22:00 en Colombia
        ClientMetricsService lateNight = new ClientMetricsService(repository,
                Clock.fixed(Instant.parse("2026-11-30T03:00:00Z"), ZoneOffset.UTC));

        ClientMetricsResponse result = lateNight.clientMetrics(ActivityPeriod.DAY);

        assertThat(result.to()).isEqualTo(TODAY);
    }
}