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

import com.comprasco.bakeprofit.metrics.SearchPeriod;
import com.comprasco.bakeprofit.metrics.dto.ProductRankingsResponse;
import com.comprasco.bakeprofit.metrics.dto.RankedProduct;
import com.comprasco.bakeprofit.metrics.repository.ProductRankingsRepository;

/** Rankings de productos más seguidos y más buscados (HU-46, RF66, decisiones D2 y D3). */
@ExtendWith(MockitoExtension.class)
class ProductRankingsServiceTest {

    // 2026-11-30 03:30 UTC es todavía 29-nov a las 22:30 en Colombia (UTC-5)
    private static final Instant NOW = Instant.parse("2026-11-30T03:30:00Z");

    @Mock
    private ProductRankingsRepository repository;

    private ProductRankingsService service;

    @BeforeEach
    void setUp() {
        service = new ProductRankingsService(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void numeraLasPosicionesDesdeUnoRespetandoElOrdenDelRepositorio() {
        when(repository.findMostFollowed(10)).thenReturn(List.of(
                new FakeRow(10L, "Leche entera", "Alqueria", "Lácteos", 7L),
                new FakeRow(20L, "Arroz blanco", null, "Granos", 7L),
                new FakeRow(30L, "Aceite", "Gourmet", "Aceites", 2L)));
        when(repository.findMostSearched(java.time.OffsetDateTime.of(2026, 10, 31, 0, 0, 0, 0,
                ZoneOffset.ofHours(-5)), 10)).thenReturn(List.of(
                        new FakeRow(20L, "Arroz blanco", null, "Granos", 12L),
                        new FakeRow(10L, "Leche entera", "Alqueria", "Lácteos", 4L)));

        ProductRankingsResponse response = service.rankings(SearchPeriod.DAYS_30, 10);

        assertThat(response.generatedAt()).isEqualTo(OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC));
        assertThat(response.mostFollowed()).containsExactly(
                new RankedProduct(1, 10L, "Leche entera", "Alqueria", "Lácteos", 7L),
                new RankedProduct(2, 20L, "Arroz blanco", null, "Granos", 7L),
                new RankedProduct(3, 30L, "Aceite", "Gourmet", "Aceites", 2L));
        assertThat(response.mostSearched()).containsExactly(
                new RankedProduct(1, 20L, "Arroz blanco", null, "Granos", 12L),
                new RankedProduct(2, 10L, "Leche entera", "Alqueria", "Lácteos", 4L));
    }

    @Test
    void sinDatosDevuelveListasVacias() {
        ProductRankingsResponse response = service.rankings(SearchPeriod.DAYS_30, 10);

        assertThat(response.mostFollowed()).isEmpty();
        assertThat(response.mostSearched()).isEmpty();
    }

    @Test
    void laVentanaDeBusquedasEmpiezaALasCeroHorasDeColombiaDelPrimerDia() {
        service.rankings(SearchPeriod.DAYS_7, 10);

        // Hoy es 29-nov en Colombia: 7 días contando hoy empiezan el 23-nov a las 00:00 (UTC-5)
        verify(repository).findMostSearched(
                OffsetDateTime.of(2026, 11, 23, 0, 0, 0, 0, ZoneOffset.ofHours(-5)), 10);
    }

    @Test
    void informaElPeriodoYLosDiasDeLaVentana() {
        ProductRankingsResponse response = service.rankings(SearchPeriod.DAYS_90, 10);

        assertThat(response.period()).isEqualTo(SearchPeriod.DAYS_90);
        assertThat(response.from()).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(response.to()).isEqualTo(LocalDate.of(2026, 11, 29));
    }

    @Test
    void ajustaElTamañoDelTopAlRangoPermitido() {
        service.rankings(SearchPeriod.DAYS_30, 0);
        service.rankings(SearchPeriod.DAYS_30, -5);
        service.rankings(SearchPeriod.DAYS_30, 500);

        verify(repository, org.mockito.Mockito.times(2)).findMostFollowed(1);
        verify(repository).findMostFollowed(ProductRankingsService.MAX_TOP);
        assertThat(service.rankings(SearchPeriod.DAYS_30, 500).limit()).isEqualTo(50);
        assertThat(service.rankings(SearchPeriod.DAYS_30, 0).limit()).isEqualTo(1);
    }

    @Test
    void elTopPorDefectoEsDiez() {
        assertThat(ProductRankingsService.DEFAULT_TOP).isEqualTo(10);
    }

    private record FakeRow(Long id, String name, String brand, String category, Long total)
            implements ProductRankingsRepository.Row {
        @Override
        public Long getId() {
            return id;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getBrand() {
            return brand;
        }

        @Override
        public String getCategory() {
            return category;
        }

        @Override
        public Long getTotal() {
            return total;
        }
    }
}