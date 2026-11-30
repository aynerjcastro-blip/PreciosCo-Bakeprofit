package com.comprasco.bakeprofit.catalogadmin.repository;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Repository;

import jakarta.persistence.EntityManager;

/**
 * Conteo de las relaciones del catálogo (HT-26, D4 y D6): un solo lugar para lo que decide si una fila
 * se puede eliminar y para los conteos que el panel muestra en cada fila. Consultas nativas, porque
 * cuentan tablas que ninguna entidad del módulo agrupa. Categorías, tiendas y productos suman aquí
 * sus conteos en sus pasos.
 */
@Repository
public class CatalogRelationsRepository {

    private static final String PRODUCTS_OF_BRAND =
            "SELECT count(*) FROM products WHERE brand_id = :brandId";
    private static final String PRODUCTS_OF_BRANDS =
            "SELECT brand_id, count(*) FROM products WHERE brand_id IN (:brandIds) GROUP BY brand_id";

    private final EntityManager entityManager;

    public CatalogRelationsRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /** Productos que tienen esta marca, activos o no. */
    public long countProductsByBrand(Long brandId) {
        Number total = (Number) entityManager.createNativeQuery(PRODUCTS_OF_BRAND)
                .setParameter("brandId", brandId)
                .getSingleResult();
        return total.longValue();
    }

    /** Productos por marca para una página de marcas, en una sola consulta; las marcas sin productos no aparecen. */
    public Map<Long, Long> countProductsByBrands(Collection<Long> brandIds) {
        if (brandIds.isEmpty()) {
            return Map.of();
        }
        List<?> rows = entityManager.createNativeQuery(PRODUCTS_OF_BRANDS)
                .setParameter("brandIds", brandIds)
                .getResultList();
        Map<Long, Long> counts = new HashMap<>();
        for (Object row : rows) {
            Object[] pair = (Object[]) row;
            counts.put(((Number) pair[0]).longValue(), ((Number) pair[1]).longValue());
        }
        return counts;
    }
}
