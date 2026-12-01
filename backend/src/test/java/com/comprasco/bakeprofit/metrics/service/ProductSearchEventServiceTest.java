package com.comprasco.bakeprofit.metrics.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.comprasco.bakeprofit.metrics.repository.ProductSearchEventRepository;

/** Registro de búsquedas por producto (HU-46, RF66, decisión D1). */
@ExtendWith(MockitoExtension.class)
class ProductSearchEventServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-30T03:30:00Z");

    @Mock
    private ProductSearchEventRepository repository;

    private ProductSearchEventService service;

    @BeforeEach
    void setUp() {
        service = new ProductSearchEventService(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void anotaLaBusquedaConLaHoraDelReloj() {
        service.record(15L);

        verify(repository).insertIfActiveProduct(15L, OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC));
    }

    @Test
    void ignoraIdsNulosONoPositivos() {
        service.record(null);
        service.record(0L);
        service.record(-3L);

        verifyNoInteractions(repository);
    }

    @Test
    void siFallaElRegistroNoRompeLaPeticion() {
        doThrow(new IllegalStateException("base caída"))
                .when(repository).insertIfActiveProduct(eq(15L), any(OffsetDateTime.class));

        assertThatCode(() -> service.record(15L)).doesNotThrowAnyException();
    }
}