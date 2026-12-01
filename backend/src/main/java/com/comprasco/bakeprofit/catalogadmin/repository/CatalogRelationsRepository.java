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
 * Conteo de las relaciones del catálogo (HT-26, D4, D6 y D7): un solo lugar para lo que decide si una
 * fila se puede eliminar y para los conteos que el panel muestra en el detalle y en cada fila del
 * listado. Consultas nativas, porque cuentan tablas que ninguna entidad del módulo agrupa. Marcas,
 * categorías, tiendas y productos.
 */
@Repository
public class CatalogRelationsRepository {

    private static final String PRODUCTS_OF_BRAND =
            "SELECT count(*) FROM products WHERE brand_id = :brandId";
    private static final String PRODUCTS_OF_BRANDS =
            "SELECT brand_id, count(*) FROM products WHERE brand_id IN (:brandIds) GROUP BY brand_id";

    // Cada columna es una tabla que referencia a la entidad, en el orden de LABELS. {id} se reemplaza por
    // ":id" (un registro) o por "e.id" (una página de registros), para escribir cada lista una sola vez.
    private static final String CATEGORY_COLUMNS = """
            (SELECT count(*) FROM categories WHERE parent_id = {id}),
            (SELECT count(*) FROM products WHERE category_id = {id}),
            (SELECT count(*) FROM stores WHERE category_id = {id}),
            (SELECT count(*) FROM scrape_targets WHERE category_id = {id})""";
    private static final String[][] CATEGORY_LABELS = {
            {"categoría hija", "categorías hijas"},
            {"producto", "productos"},
            {"tienda", "tiendas"},
            {RelationCount.SCRAPE_TARGET, RelationCount.SCRAPE_TARGETS}};

    // Lo que activar o desactivar una categoría cambia en bloque (CategoryService): en una raíz, sus
    // hijas, los productos de sus hijas y sus tiendas; en una hoja, solo sus productos. D5 lo anota en
    // el historial y D6 lo muestra antes de confirmar.
    private static final String CATEGORY_CASCADE = """
            SELECT (SELECT count(*) FROM categories WHERE parent_id = :id),
                   (SELECT count(*) FROM products p JOIN categories c ON c.id = p.category_id
                     WHERE c.parent_id = :id OR (c.id = :id AND c.parent_id IS NOT NULL)),
                   (SELECT count(*) FROM stores WHERE category_id = :id)
            """;
    private static final String[][] CASCADE_LABELS = {
            {"categoría hija", "categorías hijas"},
            {"producto", "productos"},
            {"tienda", "tiendas"}};

    private static final String STORE_COLUMNS = """
            (SELECT count(*) FROM prices WHERE store_id = {id}),
            (SELECT count(*) FROM ratings WHERE store_id = {id}),
            (SELECT count(*) FROM notifications WHERE store_id = {id}),
            (SELECT count(*) FROM scrape_targets WHERE store_id = {id}),
            (SELECT count(*) FROM scraped_offers WHERE store_id = {id}),
            (SELECT count(*) FROM store_product_links WHERE store_id = {id}),
            (SELECT count(*) FROM store_sku_ean_map WHERE store_id = {id})""";
    private static final String[][] STORE_LABELS = {
            {"precio", "precios"},
            {"calificación", "calificaciones"},
            {"notificación", "notificaciones"},
            {RelationCount.SCRAPE_TARGET, RelationCount.SCRAPE_TARGETS},
            {"oferta capturada", "ofertas capturadas"},
            {"vínculo de SKU con producto", "vínculos de SKU con producto"},
            {"equivalencia de SKU a EAN", "equivalencias de SKU a EAN"}};

    // Los comentarios cuelgan de una calificación (comments.rating_id): con calificaciones ya no se borra.
    // product_savings es una vista y product_search_events se borra en cascada: ninguna bloquea.
    private static final String PRODUCT_COLUMNS = """
            (SELECT count(*) FROM prices WHERE product_id = {id}),
            (SELECT count(*) FROM follows WHERE product_id = {id}),
            (SELECT count(*) FROM ratings WHERE product_id = {id}),
            (SELECT count(*) FROM notifications WHERE product_id = {id}),
            (SELECT count(*) FROM store_product_links WHERE product_id = {id})""";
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
        return relationsOf(single(CATEGORY_COLUMNS), categoryId, CATEGORY_LABELS);
    }

    /**
     * Lo que activar o desactivar la categoría cambia en bloque: categorías hijas, productos y tiendas,
     * incluidas las relaciones en cero. Sin hijas ni tiendas ni productos, no hay cascada que anotar.
     */
    public List<RelationCount> cascadeOfCategory(Long categoryId) {
        return relationsOf(CATEGORY_CASCADE, categoryId, CASCADE_LABELS);
    }

    /** Lo que referencia a una tienda, incluidas las relaciones en cero. */
    public List<RelationCount> relationsOfStore(Long storeId) {
        return relationsOf(single(STORE_COLUMNS), storeId, STORE_LABELS);
    }

    /** Lo que referencia a un producto, incluidas las relaciones en cero. */
    public List<RelationCount> relationsOfProduct(Long productId) {
        return relationsOf(single(PRODUCT_COLUMNS), productId, PRODUCT_LABELS);
    }

    /** D7: las relaciones de una página de categorías en una sola consulta, por id. */
    public Map<Long, List<RelationCount>> relationsOfCategories(Collection<Long> categoryIds) {
        return relationsOfMany(many(CATEGORY_COLUMNS, "categories"), categoryIds, CATEGORY_LABELS);
    }

    /** D7: las relaciones de una página de tiendas en una sola consulta, por id. */
    public Map<Long, List<RelationCount>> relationsOfStores(Collection<Long> storeIds) {
        return relationsOfMany(many(STORE_COLUMNS, "stores"), storeIds, STORE_LABELS);
    }

    /** D7: las relaciones de una página de productos en una sola consulta, por id. */
    public Map<Long, List<RelationCount>> relationsOfProducts(Collection<Long> productIds) {
        return relationsOfMany(many(PRODUCT_COLUMNS, "products"), productIds, PRODUCT_LABELS);
    }

    private static String single(String columns) {
        return "SELECT " + columns.replace("{id}", ":id");
    }

    private static String many(String columns, String table) {
        return "SELECT e.id, " + columns.replace("{id}", "e.id") + " FROM " + table + " e WHERE e.id IN (:ids)";
    }

    private List<RelationCount> relationsOf(String sql, Long id, String[][] labels) {
        Object[] row = (Object[]) entityManager.createNativeQuery(sql)
                .setParameter("id", id)
                .getSingleResult();
        return counts(row, 0, labels);
    }

    private Map<Long, List<RelationCount>> relationsOfMany(String sql, Collection<Long> ids, String[][] labels) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<?> rows = entityManager.createNativeQuery(sql)
                .setParameter("ids", ids)
                .getResultList();
        Map<Long, List<RelationCount>> byId = new HashMap<>();
        for (Object result : rows) {
            Object[] row = (Object[]) result;
            byId.put(((Number) row[0]).longValue(), counts(row, 1, labels));
        }
        return byId;
    }

    // Las columnas de conteo empiezan en offset: 0 con un registro, 1 cuando la primera columna es el id
    private static List<RelationCount> counts(Object[] row, int offset, String[][] labels) {
        List<RelationCount> counts = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) {
            counts.add(new RelationCount(labels[i][0], labels[i][1], ((Number) row[offset + i]).longValue()));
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