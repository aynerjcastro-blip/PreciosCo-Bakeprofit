package com.comprasco.bakeprofit.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

/** Periodos del ranking de búsquedas (HU-46, RF66, decisión D3). */
class SearchPeriodTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 29);

    @Test
    void ofreceSieteTreintaYNoventaDias() {
        assertThat(SearchPeriod.values()).extracting(SearchPeriod::days).containsExactly(7, 30, 90);
    }

    @Test
    void laVentanaIncluyeHoyComoUltimoDia() {
        assertThat(SearchPeriod.DAYS_7.firstDay(TODAY)).isEqualTo(LocalDate.of(2026, 11, 23));
        assertThat(SearchPeriod.DAYS_30.firstDay(TODAY)).isEqualTo(LocalDate.of(2026, 10, 31));
        assertThat(SearchPeriod.DAYS_90.firstDay(TODAY)).isEqualTo(LocalDate.of(2026, 9, 1));
    }
}