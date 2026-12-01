package com.comprasco.bakeprofit.catalogadmin.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;

/** Evita que alguien quite por error la restricción de rol del controlador de marcas (HT-26, RN-09). */
class AdminBrandControllerTest {

    @Test
    void todoElControladorExigeElRolAdmin() {
        PreAuthorize rule = AdminBrandController.class.getAnnotation(PreAuthorize.class);

        assertThat(rule).isNotNull();
        assertThat(rule.value()).isEqualTo("hasRole('ADMIN')");
    }

    @Test
    void viveBajoElNamespaceDeAdministracionDelCatalogo() {
        RequestMapping mapping = AdminBrandController.class.getAnnotation(RequestMapping.class);

        assertThat(mapping).isNotNull();
        assertThat(mapping.value()).containsExactly("/api/admin/catalog/brands");
    }
}
