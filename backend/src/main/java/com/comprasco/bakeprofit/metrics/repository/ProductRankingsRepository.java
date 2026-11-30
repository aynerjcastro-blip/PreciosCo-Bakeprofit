package com.comprasco.bakeprofit.metrics.repository;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.comprasco.bakeprofit.follow.entity.Follow;

/**
 * Consultas de los rankings de productos (HU-46, RF66). Es SQL nativo porque agrupa y ordena por
 * conteo con desempate.
 */
public interface ProductRankingsRepository extends Repository<Follow, Long> {

    /** Una fila de resultado: el producto y su conteo. */
    interface Row {
        Long getId();

        String getName();

        String getBrand();

        String getCategory();

        Long getTotal();
    }

    /**
     * Productos más seguidos (D2). Cuenta todo seguimiento de un cliente activo (rol USER, activo y no
     * eliminado), aunque tenga el aviso pausado ({@code notification_active}) o bloqueado por el plan
     * ({@code blocked_by_plan}): el cliente sigue interesado. Excluye productos inactivos. Empates:
     * por nombre y luego por id, para que el orden sea estable.
     */
    @Query(value = """
            SELECT p.id AS id, p.name AS name, b.name AS brand, c.name AS category, COUNT(*) AS total
            FROM follows f
            JOIN users u ON u.id = f.user_id
            JOIN products p ON p.id = f.product_id
            LEFT JOIN brands b ON b.id = p.brand_id
            LEFT JOIN categories c ON c.id = p.category_id
            WHERE u.role = 'USER' AND u.active AND u.deleted_at IS NULL
              AND p.active
            GROUP BY p.id, p.name, b.name, c.name
            ORDER BY total DESC, p.name ASC, p.id ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<Row> findMostFollowed(@Param("limit") int limit);

    /**
     * Productos más buscados desde {@code since} (D1 y D3): cada fila de {@code product_search_events} es
     * un cliente que abrió el producto desde los resultados de una búsqueda. Excluye productos
     * inactivos. Empates: por nombre y luego por id.
     */
    @Query(value = """
            SELECT p.id AS id, p.name AS name, b.name AS brand, c.name AS category, COUNT(*) AS total
            FROM product_search_events e
            JOIN products p ON p.id = e.product_id
            LEFT JOIN brands b ON b.id = p.brand_id
            LEFT JOIN categories c ON c.id = p.category_id
            WHERE e.searched_at >= :since
              AND p.active
            GROUP BY p.id, p.name, b.name, c.name
            ORDER BY total DESC, p.name ASC, p.id ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<Row> findMostSearched(@Param("since") OffsetDateTime since, @Param("limit") int limit);
}