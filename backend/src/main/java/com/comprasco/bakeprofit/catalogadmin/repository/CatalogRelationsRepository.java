package com.comprasco.bakeprofit.catalogadmin.repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Repository;

import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;

import jakarta.persistence.EntityManager;

/**
 * Conteo de las relaciones del catálogo (HT-26, D4 y D6): un solo lugar para lo que decide si una fila
 * se puede eliminar y para los conteos que el panel muestra en cada fila. Consultas nativas, porque
 * cuentan tablas que ninguna entidad del módulo agrupa. Marcas, categorías, tiendas y productos.
 */
@Repository
public class CatalogRelationsRepository {

    private static final String PRODUCTS_OF_BRAND =
            "SELECT count(*) FROM products WHERE brand_id = :brandId";
    private static final String PRODUCTS_OF_BRANDS =
            "SELECT brand_id, count(*) FROM products WHERE brand_id IN (:brandIds) GROUP BY brand_id";

    // Una sola consulta por entidad: cada columna es una tabla que la referencia, en el orden de LABELS.
    private static final String CATEGORY_RELATIONS = """
            SELECT (SELECT count(*) FROM categories WHERE parent_id = :id),
                   (SELECT count(*) FROM products WHERE category_id = :id),
                   (SELECT count(*) FROM stores WHERE category_id = :id),
                   (SELECT count(*) FROM scrape_targets WHERE category_id = :id)
            """;
    private static final String[][] CATEGORY_LABELS = {
            {"categoría hija", "categorías hijas"},
            {"producto", "productos"},
            {"tienda", "tiendas"},
            {"objetivo de scraping", "objetivos de scraping"}};

    private static final String STORE_RELATIONS = """
            SELECT (SELECT count(*) FROM prices WHERE store_id = :id),
                   (SELECT count(*) FROM ratings WHERE store_id = :id),
                   (SELECT count(*) FROM notifications WHERE store_id = :id),
                   (SELECT count(*) FROM scrape_targets WHERE store_id = :id),
                   (SELECT count(*) FROM scraped_offers WHERE store_id = :id),
                   (SELECT count(*) FROM store_product_links WHERE store_id = :id),
                   (SELECT count(*) FROM store_sku_ean_map WHERE store_id = :id)
            """;
    private static final String[][] STORE_LABELS = {
            {"precio", "precios"},
            {"calificación", "calificaciones"},
            {"notificación", "notificaciones"},
            {"objetivo de scraping", "objetivos de scraping"},
            {"oferta capturada", "ofertas capturadas"},
            {"vínculo de SKU con producto", "vínculos de SKU con producto"},
            {"equivalencia de SKU a EAN", "equivalencias de SKU a EAN"}};

    // Los comentarios cuelgan de una calificación (comments.rating_id): con calificaciones ya no se borra.
    // product_savings es una vista y product_search_events se borra en cascada: ninguna bloquea.
    private static final String PRODUCT_RELATIONS = """
            SELECT (SELECT count(*) FROM prices WHERE product_id = :id),
                   (SELECT count(*) FROM follows WHERE product_id = :id),
                   (SELECT count(*) FROM ratings WHERE product_id = :id),
                   (SELECT count(*) FROM notifications WHERE product_id = :id),
                   (SELECT count(*) FROM store_product_links WHERE product_id = :id)
            """;
    private static final String[][] PRODUCT_LABELS = {
            {"precio", "precios"},
            {"seguimiento", "seguimientos"},
            {"calificación", "calificaciones"},
            {"notificación", "notificaciones"},
            {"vínculo de SKU con producto", "vínculos de SKU con producto"}};

    private final EntityManager entityManager;

    public CatalogRelationsRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /** Lo que referencia a una categoría, incluidas las relaciones en cero (D6 las muestra; D4 usa las que existen). */
    public List<RelationCount> relationsOfCategory(Long categoryId) {
        return relationsOf(CATEGORY_RELATIONS, categoryId, CATEGORY_LABELS);
    }

    /** Lo que referencia a una tienda, incluidas las relaciones en cero. */
    public List<RelationCount> relationsOfStore(Long storeId) {
        return relationsOf(STORE_RELATIONS, storeId, STORE_LABELS);
    }

    /** Lo que referencia a un producto, incluidas las relaciones en cero. */
    public List<RelationCount> relationsOfProduct(Long productId) {
        return relationsOf(PRODUCT_RELATIONS, productId, PRODUCT_LABELS);
    }

    private List<RelationCount> relationsOf(String sql, Long id, String[][] labels) {
        Object[] row = (Object[]) entityManager.createNativeQuery(sql)
                .setParameter("id", id)
                .getSingleResult();
        List<RelationCount> counts = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) {
            counts.add(new RelationCount(labels[i][0], labels[i][1], ((Number) row[i]).longValue()));
        }
        return counts;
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
