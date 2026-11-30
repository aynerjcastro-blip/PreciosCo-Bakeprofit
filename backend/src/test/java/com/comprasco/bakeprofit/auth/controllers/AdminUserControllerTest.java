package com.comprasco.bakeprofit.auth.controllers;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

/** Evita que alguien quite por error la restricción de rol del controlador (HU-44, SCRUM-377). */
class AdminUserControllerTest {

    @Test
    void todoElControladorExigeElRolAdmin() {
        PreAuthorize rule = AdminUserController.class.getAnnotation(PreAuthorize.class);

        assertThat(rule).isNotNull();
        assertThat(rule.value()).isEqualTo("hasRole('ADMIN')");
    }
}