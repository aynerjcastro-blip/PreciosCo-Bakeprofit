package com.comprasco.bakeprofit.metrics.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

/** Evita que alguien quite por error la restricción de rol del controlador (HU-46, RF66). */
class ProductRankingsControllerTest {

    @Test
    void todoElControladorExigeElRolAdmin() {
        PreAuthorize rule = ProductRankingsController.class.getAnnotation(PreAuthorize.class);

        assertThat(rule).isNotNull();
        assertThat(rule.value()).isEqualTo("hasRole('ADMIN')");
    }
}