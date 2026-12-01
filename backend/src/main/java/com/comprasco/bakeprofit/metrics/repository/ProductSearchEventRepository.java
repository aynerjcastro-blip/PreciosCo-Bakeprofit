package com.comprasco.bakeprofit.metrics.repository;

import java.time.OffsetDateTime;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.metrics.entity.ProductSearchEvent;

public interface ProductSearchEventRepository extends JpaRepository<ProductSearchEvent, Long> {

    /**
     * Anota una búsqueda atribuida al producto, solo si el producto existe y está activo (D1).
     *
     * @return 1 si se guardó el evento; 0 si el producto no existe o está inactivo
     */
    @Transactional
    @Modifying
    @Query(value = """
            INSERT INTO product_search_events (product_id, searched_at)
            SELECT p.id, :at
            FROM products p
            WHERE p.id = :productId AND p.active = true
            """, nativeQuery = true)
    int insertIfActiveProduct(@Param("productId") Long productId, @Param("at") OffsetDateTime at);
}