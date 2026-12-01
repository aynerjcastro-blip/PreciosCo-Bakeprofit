package com.comprasco.bakeprofit.catalogadmin.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** Seguridad y rutas del historial del catálogo (HT-26, D5, RN-09). */
class AdminCatalogHistoryControllerTest {

    @Test
    void todoElControladorExigeElRolAdmin() {
        PreAuthorize rule = AdminCatalogHistoryController.class.getAnnotation(PreAuthorize.class);

        assertThat(rule).isNotNull();
        assertThat(rule.value()).isEqualTo("hasRole('ADMIN')");
    }

    @Test
    void viveBajoElNamespaceDeAdministracionDelCatalogo() {
        RequestMapping mapping = AdminCatalogHistoryController.class.getAnnotation(RequestMapping.class);

        assertThat(mapping).isNotNull();
        assertThat(mapping.value()).containsExactly("/api/admin/catalog");
    }

    @Test
    void ofreceElHistorialDeLasCuatroEntidades() {
        List<String> routes = Arrays.stream(AdminCatalogHistoryController.class.getDeclaredMethods())
                .map(method -> method.getAnnotation(GetMapping.class))
                .filter(Objects::nonNull)
                .map(mapping -> mapping.value()[0])
                .toList();

        assertThat(routes).containsExactlyInAnyOrder(
                "/brands/{id}/history",
                "/categories/{id}/history",
                "/stores/{id}/history",
                "/products/{id}/history");
    }
}