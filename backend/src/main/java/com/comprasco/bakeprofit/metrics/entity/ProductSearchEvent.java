package com.comprasco.bakeprofit.metrics.entity;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Un cliente abrió un producto desde los resultados de una búsqueda (HU-46, RF66, decisión D1).
 *
 * <p>Por privacidad (D4) solo guarda el producto y la fecha: ni cliente, ni IP, ni el texto buscado.
 * Las filas se insertan con {@code ProductSearchEventRepository#insertIfActiveProduct} y nunca se
 * editan.
 */
@Entity
@Getter
@NoArgsConstructor
@Table(name = "product_search_events")
public class ProductSearchEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false, insertable = false, updatable = false)
    private Long productId;

    @Column(name = "searched_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime searchedAt;
}