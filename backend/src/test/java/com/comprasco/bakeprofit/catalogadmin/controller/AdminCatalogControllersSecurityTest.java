package com.comprasco.bakeprofit.catalogadmin.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Seguridad de la administración del catálogo (HT-26, D2, RN-09): todos los controladores viven bajo
 * {@code /api/admin/catalog/} y exigen el rol ADMIN en toda la clase.
 */
class AdminCatalogControllersSecurityTest {

    private static final List<Class<?>> CONTROLLERS = List.of(
            AdminCategoryController.class,
            AdminStoreController.class,
            AdminProductController.class);

    @Test
    void todosExigenElRolAdmin() {
        for (Class<?> controller : CONTROLLERS) {
            PreAuthorize rule = controller.getAnnotation(PreAuthorize.class);

            assertThat(rule).as(controller.getSimpleName()).isNotNull();
            assertThat(rule.value()).as(controller.getSimpleName()).isEqualTo("hasRole('ADMIN')");
        }
    }

    @Test
    void viveBajoElNamespaceDeAdministracionDelCatalogo() {
        for (Class<?> controller : CONTROLLERS) {
            RequestMapping mapping = controller.getAnnotation(RequestMapping.class);

            assertThat(mapping).as(controller.getSimpleName()).isNotNull();
            assertThat(mapping.value()).as(controller.getSimpleName()).hasSize(1);
            assertThat(mapping.value()[0]).as(controller.getSimpleName()).startsWith("/api/admin/catalog/");
        }
    }

    @Test
    void cadaUnoOfreceEliminarPorIdConDelete() throws NoSuchMethodException {
        for (Class<?> controller : CONTROLLERS) {
            Method delete = controller.getMethod("delete", Long.class);

            DeleteMapping mapping = delete.getAnnotation(DeleteMapping.class);
            assertThat(mapping).as(controller.getSimpleName()).isNotNull();
            assertThat(mapping.value()).as(controller.getSimpleName()).containsExactly("/{id}");
        }
    }
}
