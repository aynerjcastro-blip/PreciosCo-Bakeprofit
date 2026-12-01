package com.comprasco.bakeprofit.price.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.comprasco.bakeprofit.price.dto.ProductImage;
import com.comprasco.bakeprofit.price.dto.ProductOffer;
import com.comprasco.bakeprofit.price.entity.Price;

public interface PriceRepository extends JpaRepository<Price, Long> {

    /**
     * Precio vigente del producto en cada tienda activa, de menor a mayor
     * (comparador, RF07).
     * Una tienda inactiva no se compara: el visitante no la ve en la búsqueda ni en
     * el selector.
     */
    @Query("""
                SELECT p FROM Price p
                WHERE p.product.id = :productId
                AND p.store.active = true
                AND p.registrationDate = (
                    SELECT MAX(p2.registrationDate)
                    FROM Price p2
                    WHERE p2.product.id = p.product.id
                    AND p2.store.id = p.store.id
                )
                ORDER BY p.value ASC
            """)
    List<Price> findRecentPricesByProduct(@Param("productId") Long productId);

    /**
     * El precio más bajo entre las tiendas activas: el primero del comparador
     * (Seguidos, RF27).
     */
    @Query("""
                SELECT MIN(p.value) FROM Price p
                WHERE p.product.id = :productId
                AND p.store.active = true
                AND p.registrationDate = (
                    SELECT MAX(p2.registrationDate)
                    FROM Price p2
                    WHERE p2.product.id = p.product.id
                    AND p2.store.id = p.store.id
                )
            """)
    java.math.BigDecimal findMinPriceByProduct(@Param("productId") Long productId);

    /**
     * Fotos de los precios vigentes de varios productos, para la vista previa de la
     * búsqueda.
     * Usa el mismo precio vigente y las mismas tiendas activas que el comparador, y
     * deja la
     * foto del precio más bajo primero (la misma que el comparador usa en su
     * cabecera): quien
     * llama se queda con la primera de cada producto. Un precio vigente sin foto no
     * aparece;
     * un producto sin ninguna foto simplemente no tiene fila.
     */
    @Query("""
                SELECT new com.comprasco.bakeprofit.price.dto.ProductImage(p.product.id, p.imageUrl)
                FROM Price p
                WHERE p.product.id IN :productIds
                AND p.store.active = true
                AND p.imageUrl IS NOT NULL
                AND p.imageUrl <> ''
                AND p.registrationDate = (
                    SELECT MAX(p2.registrationDate)
                    FROM Price p2
                    WHERE p2.product.id = p.product.id
                    AND p2.store.id = p.store.id
                )
                ORDER BY p.value ASC, p.id ASC
            """)
    List<ProductImage> findCurrentImagesByProductIds(@Param("productIds") Collection<Long> productIds);

    boolean existsByProductIdAndStoreId(Long productId, Long storeId);

    /**
     * Los dos precios más recientes de un producto en una tienda (el último y el
     * anterior).
     */
    List<Price> findTop2ByProductIdAndStoreIdOrderByRegistrationDateDescIdDesc(Long productId, Long storeId);

    /** El periodo de precio más reciente del producto en la tienda. */
    Optional<Price> findFirstByProductIdAndStoreIdOrderByRegistrationDateDescIdDesc(Long productId, Long storeId);

    /** Tiendas que tienen al menos un precio del producto. */
    @Query("SELECT DISTINCT p.store.id FROM Price p WHERE p.product.id = :productId")
    List<Long> findStoreIdsByProductId(@Param("productId") Long productId);

    @Query("""
                SELECT new com.comprasco.bakeprofit.price.dto.ProductOffer(
                    p.product.id, p.store.id, p.store.name, p.value, p.lastSeenAt, p.productUrl)
                FROM Price p
                WHERE p.product.id IN :productIds
                  AND p.store.active = true
                  AND p.registrationDate = (
                      SELECT MAX(p2.registrationDate) FROM Price p2
                      WHERE p2.product.id = p.product.id AND p2.store.id = p.store.id)
                ORDER BY p.product.id, p.value ASC, p.id ASC
            """)
    List<ProductOffer> findCurrentOffersByProductIds(@Param("productIds") Collection<Long> productIds);

    /**
     * Precios vigentes de los productos con su nombre, unidad, marca, tienda y
     * URL, en UNA sola consulta (contexto del asistente de IA). Mismo criterio
     * de vigencia que {@link #findCurrentOffersByProductIds}.
     */
    /**
     * Periodos de precio de un producto que siguen vigentes o se vieron desde {@code since}, en todas
     * las tiendas (activas o no), en orden por tienda y por fecha (HT-27). Un periodo que empezó antes
     * de {@code since} se incluye si se vio después: la gráfica lo recorta al rango.
     */
    @Query("""
                SELECT new com.comprasco.bakeprofit.price.dto.PriceHistoryRow(
                    p.id, s.id, s.name, s.active, p.value, p.registrationDate, p.lastSeenAt,
                    p.source, p.productUrl)
                FROM Price p
                JOIN p.store s
                WHERE p.product.id = :productId
                  AND p.lastSeenAt >= :since
                ORDER BY s.name, s.id, p.registrationDate, p.id
            """)
    List<com.comprasco.bakeprofit.price.dto.PriceHistoryRow> findHistoryByProductId(
            @Param("productId") Long productId, @Param("since") java.time.LocalDateTime since);

    @Query("""
                SELECT new com.comprasco.bakeprofit.price.dto.CatalogOfferRow(
                    pr.id, pr.name, pr.unit, b.name, s.name, p.value, p.productUrl, pr.requiresPrescription)
                FROM Price p
                JOIN p.product pr
                LEFT JOIN pr.brand b
                JOIN p.store s
                WHERE pr.id IN :productIds
                  AND s.active = true
                  AND p.registrationDate = (
                      SELECT MAX(p2.registrationDate) FROM Price p2
                      WHERE p2.product.id = p.product.id AND p2.store.id = p.store.id)
                ORDER BY pr.id, p.value ASC, p.id ASC
            """)
    List<com.comprasco.bakeprofit.price.dto.CatalogOfferRow> findCatalogOffersByProductIds(
            @Param("productIds") Collection<Long> productIds);
}