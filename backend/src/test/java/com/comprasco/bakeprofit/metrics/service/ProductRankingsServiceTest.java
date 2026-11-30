package com.comprasco.bakeprofit.metrics.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.comprasco.bakeprofit.metrics.dto.ProductRankingsResponse;
import com.comprasco.bakeprofit.metrics.dto.RankedProduct;
import com.comprasco.bakeprofit.metrics.repository.ProductRankingsRepository;

/** Ranking de productos más seguidos (HU-46, RF66, decisión D2). */
@ExtendWith(MockitoExtension.class)
class ProductRankingsServiceTest {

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
        when(repository.findMostFollowed(ProductRankingsService.TOP_SIZE)).thenReturn(List.of(
                new FakeRow(10L, "Leche entera", "Alqueria", "Lácteos", 7L),
                new FakeRow(20L, "Arroz blanco", null, "Granos", 7L),
                new FakeRow(30L, "Aceite", "Gourmet", "Aceites", 2L)));

        ProductRankingsResponse response = service.rankings();

        assertThat(response.generatedAt()).isEqualTo(OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC));
        assertThat(response.mostFollowed()).containsExactly(
                new RankedProduct(1, 10L, "Leche entera", "Alqueria", "Lácteos", 7L),
                new RankedProduct(2, 20L, "Arroz blanco", null, "Granos", 7L),
                new RankedProduct(3, 30L, "Aceite", "Gourmet", "Aceites", 2L));
    }

    @Test
    void sinSeguimientosDevuelveUnaListaVacia() {
        when(repository.findMostFollowed(ProductRankingsService.TOP_SIZE)).thenReturn(List.of());

        assertThat(service.rankings().mostFollowed()).isEmpty();
    }

    @Test
    void pideElTopPorDefecto() {
        when(repository.findMostFollowed(10)).thenReturn(List.of());

        service.rankings();

        verify(repository).findMostFollowed(10);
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