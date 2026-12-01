package com.comprasco.bakeprofit.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.comprasco.bakeprofit.metrics.controller.ProductSearchEventController;
import com.comprasco.bakeprofit.metrics.entity.ProductSearchEvent;
import com.comprasco.bakeprofit.metrics.repository.ProductSearchEventRepository;
import com.comprasco.bakeprofit.metrics.service.ProductSearchEventService;

/**
 * Privacidad del registro de búsquedas (HU-46, RF66, decisión D4): el evento guarda solo el producto y
 * la fecha; sin cliente, IP ni texto buscado. Estas pruebas fallan si alguien agrega un dato personal a
 * la entidad o a la ruta que la llena.
 */
class ProductSearchEventPrivacyTest {

    @Test
    void laEntidadSoloGuardaProductoYFecha() {
        List<String> fields = Arrays.stream(ProductSearchEvent.class.getDeclaredFields())
                .filter(field -> !field.isSynthetic())
                .map(Field::getName)
                .toList();

        assertThat(fields).containsExactlyInAnyOrder("id", "productId", "searchedAt");
    }

    @Test
    void elEndpointSoloRecibeElIdDelProducto() {
        List<Method> methods = methodsNamed(ProductSearchEventController.class, "record");

        assertThat(methods).hasSize(1);
        assertThat(methods.getFirst().getParameterTypes()).containsExactly(Long.class);
    }

    @Test
    void elServicioSoloRecibeElIdDelProducto() {
        List<Method> methods = methodsNamed(ProductSearchEventService.class, "record");

        assertThat(methods).hasSize(1);
        assertThat(methods.getFirst().getParameterTypes()).containsExactly(Long.class);
    }

    @Test
    void elRepositorioSoloRecibeProductoYFecha() {
        List<Method> methods = methodsNamed(ProductSearchEventRepository.class, "insertIfActiveProduct");

        assertThat(methods).hasSize(1);
        assertThat(methods.getFirst().getParameterTypes()).containsExactly(Long.class, OffsetDateTime.class);
    }

    private static List<Method> methodsNamed(Class<?> type, String name) {
        return Arrays.stream(type.getDeclaredMethods())
                .filter(method -> method.getName().equals(name))
                .toList();
    }
}