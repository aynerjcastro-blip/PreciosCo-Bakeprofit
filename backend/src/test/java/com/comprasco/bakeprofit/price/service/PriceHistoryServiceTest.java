package com.comprasco.bakeprofit.price.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.catalog.exception.InvalidSearchFilterException;
import com.comprasco.bakeprofit.catalog.exception.ProductNotFoundException;
import com.comprasco.bakeprofit.catalog.repository.ProductRepository;
import com.comprasco.bakeprofit.price.dto.PriceHistoryResponse;
import com.comprasco.bakeprofit.price.dto.PriceHistoryResponse.StoreSeries;
import com.comprasco.bakeprofit.price.dto.PriceHistoryRow;
import com.comprasco.bakeprofit.price.repository.PriceRepository;

/** HT-27 · RF44 · RF68: series históricas de precios por producto y tienda. */
class PriceHistoryServiceTest {

    private static final Duration THREE_DAYS = Duration.ofDays(3);
    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final PriceRepository priceRepository = mock(PriceRepository.class);
    private PriceHistoryService service;

    @BeforeEach
    void setUp() {
        // "Hoy" fijo: 30 de noviembre de 2026 en Colombia
        Clock clock = Clock.fixed(Instant.parse("2026-11-30T15:00:00Z"), BOGOTA);
        service = new PriceHistoryService(productRepository, priceRepository, clock, THREE_DAYS);
        Product product = new Product();
        product.setName("Arroz Diana 500 g");
        when(productRepository.findById(7L)).thenReturn(Optional.of(product));
    }

    @Test
    void twoStores_giveTwoSeries_inChronologicalOrder() {
        when(priceRepository.findHistoryByProductId(eq(7L), any())).thenReturn(List.of(
                row(1L, 1L, "D1", "1990", "2026-11-01T08:00", "2026-11-10T08:00"),
                row(2L, 1L, "D1", "2100", "2026-11-10T20:00", "2026-11-29T08:00"),
                row(3L, 2L, "Olímpica", "2300", "2026-11-05T08:00", "2026-11-29T08:00")));

        PriceHistoryResponse response = service.history(7L, 90);

        assertThat(response.productName()).isEqualTo("Arroz Diana 500 g");
        assertThat(response.stores()).extracting(StoreSeries::storeName).containsExactly("D1", "Olímpica");
        StoreSeries d1 = response.stores().getFirst();
        assertThat(d1.periods()).extracting(p -> p.value().toPlainString()).containsExactly("1990", "2100");
        assertThat(d1.periods().get(0).from()).isBefore(d1.periods().get(1).from());
    }

    @Test
    void gapLongerThanThreshold_cutsTheSeries_shorterKeepsItJoined() {
        List<StoreSeries> series = PriceHistoryService.group(List.of(
                row(1L, 1L, "D1", "1990", "2026-11-01T08:00", "2026-11-05T08:00"),
                // 3 días exactos después: sigue unida (el umbral es inclusivo)
                row(2L, 1L, "D1", "2050", "2026-11-08T08:00", "2026-11-10T08:00"),
                // 3 días y 1 minuto después: hueco, se corta
                row(3L, 1L, "D1", "2100", "2026-11-13T08:01", "2026-11-20T08:00")), THREE_DAYS);

        assertThat(series.getFirst().periods())
                .extracting(PriceHistoryResponse.Period::continuesToNext)
                .containsExactly(true, false, false);
    }

    @Test
    void rangeStartsDaysMinusOneBeforeToday_andIsPassedToTheQuery() {
        when(priceRepository.findHistoryByProductId(eq(7L), any())).thenReturn(List.of());

        PriceHistoryResponse response = service.history(7L, 30);

        assertThat(response.from()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(response.to()).isEqualTo(LocalDate.of(2026, 11, 30));
        verify(priceRepository).findHistoryByProductId(7L, LocalDateTime.of(2026, 11, 1, 0, 0));
    }

    @Test
    void withoutRange_returnsTheWholeHistory() {
        when(priceRepository.findHistoryByProductId(eq(7L), any())).thenReturn(List.of());

        assertThat(service.history(7L, null).from()).isNull();
    }

    @Test
    void noPrices_giveAnEmptyListOfStores() {
        when(priceRepository.findHistoryByProductId(eq(7L), any())).thenReturn(List.of());

        PriceHistoryResponse response = service.history(7L, 90);

        assertThat(response.stores()).isEmpty();
        assertThat(response.gapThresholdHours()).isEqualTo(72);
    }

    @Test
    void inactiveStoreKeepsItsHistory_flaggedAsInactive() {
        List<StoreSeries> series = PriceHistoryService.group(List.of(
                new PriceHistoryRow(1L, 9L, "Éxito", false, new BigDecimal("5200"),
                        LocalDateTime.parse("2026-10-01T08:00"), LocalDateTime.parse("2026-10-20T08:00"),
                        "scraper", null)), THREE_DAYS);

        assertThat(series.getFirst().active()).isFalse();
    }

    @Test
    void unknownProduct_is404_andDoesNotQueryPrices() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.history(99L, 90)).isInstanceOf(ProductNotFoundException.class);
        verify(priceRepository, never()).findHistoryByProductId(any(), any());
    }

    @Test
    void rangeOutsideLimits_is400() {
        assertThatThrownBy(() -> service.history(7L, 0)).isInstanceOf(InvalidSearchFilterException.class);
        assertThatThrownBy(() -> service.history(7L, PriceHistoryService.MAX_DAYS + 1))
                .isInstanceOf(InvalidSearchFilterException.class);
    }

    private static PriceHistoryRow row(Long id, Long storeId, String store, String value, String from,
            String lastSeen) {
        return new PriceHistoryRow(id, storeId, store, true, new BigDecimal(value),
                LocalDateTime.parse(from), LocalDateTime.parse(lastSeen), "scraper " + store,
                "https://tienda.example/" + id);
    }
}
