package com.comprasco.bakeprofit.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

import com.comprasco.bakeprofit.auth.dto.AdminUserSummaryResponse;
import com.comprasco.bakeprofit.auth.repository.UserRepository;

/** Resumen de clientes para las tarjetas del panel (HU-44). */
class AdminUserSummaryServiceTest {

    @Test
    @SuppressWarnings("unchecked")
    void returnsTheFiveCountsInOrder_andTheFirstDayOfTheMonth() {
        UserRepository repository = mock(UserRepository.class);
        // total, activos, premium, registros del mes, registros del mes anterior
        when(repository.count(any(Specification.class))).thenReturn(24L, 23L, 1L, 5L, 3L);
        Clock clock = Clock.fixed(Instant.parse("2026-11-30T15:00:00Z"), ZoneId.of("America/Bogota"));

        AdminUserSummaryResponse summary = new AdminUserSummaryService(repository, clock).summary();

        assertThat(summary.total()).isEqualTo(24);
        assertThat(summary.active()).isEqualTo(23);
        assertThat(summary.premium()).isEqualTo(1);
        assertThat(summary.registeredThisMonth()).isEqualTo(5);
        assertThat(summary.registeredLastMonth()).isEqualTo(3);
        assertThat(summary.monthStart()).isEqualTo(LocalDate.of(2026, 11, 1));
        verify(repository, times(5)).count(any(Specification.class));
    }

    @Test
    void monthStartUsesTheConfiguredZone() {
        UserRepository repository = mock(UserRepository.class);
        // 1 de diciembre 03:00 UTC = 30 de noviembre 22:00 en Colombia: sigue siendo noviembre
        Clock clock = Clock.fixed(Instant.parse("2026-12-01T03:00:00Z"), ZoneId.of("America/Bogota"));

        assertThat(new AdminUserSummaryService(repository, clock).summary().monthStart())
                .isEqualTo(LocalDate.of(2026, 11, 1));
    }
}
