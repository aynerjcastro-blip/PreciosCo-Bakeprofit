package com.comprasco.bakeprofit.staging.resolver;

import java.util.HashMap;
import java.util.Map;

import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.catalog.util.ManufacturerReference;
import com.comprasco.bakeprofit.staging.entity.ScrapedOffer;

/**
 * Identidad de un repuesto leída de la oferta cruda (ADR-01, DECISIONS "Repuestos en el procesador").
 *
 * <p>
 * El scraper de repuestos no trae EAN: deja la referencia normalizada en {@code store_sku} y su
 * procedencia en {@code reason}, con el contrato {@code ref_raw=...|src=...|brand_src=...|notas=...}.
 * </p>
 * <ul>
 * <li><b>Global</b>: la referencia es del fabricante u OEM ({@code src=OEM_OR_MFG}) y hay marca. Se
 * empareja entre tiendas por marca + referencia normalizada ({@code uq_products_brand_ref}).</li>
 * <li><b>Local</b>: la referencia es un código propio de la tienda ({@code STORE_INTERNAL}), no tiene
 * marca o no cabe en la columna. El producto es de esa sola tienda y se reconoce por su código
 * ({@code store_product_links}); nunca se cruza con otra tienda.</li>
 * </ul>
 *
 * @param reference       referencia o código normalizado (solo letras y números en mayúsculas)
 * @param manufacturerRef texto que se guarda en {@code products.manufacturer_ref}; solo en la global
 * @param brandName       marca normalizada por el scraper, o nulo
 * @param brandPublished  la tienda publica la marca en su ficha (no se dedujo del título)
 * @param global          identidad por marca + referencia del fabricante
 */
public record ReferenceIdentity(String reference, String manufacturerRef, String brandName,
                                boolean brandPublished, boolean global) {

    /** Procedencia de la referencia que el scraper escribe en {@code src}. */
    static final String MANUFACTURER_SOURCE = "OEM_OR_MFG";
    /** Procedencia de la marca que el scraper escribe en {@code brand_src}. */
    static final String PUBLISHED_BRAND = "PUBLISHED";

    /** Longitud de {@code products.manufacturer_ref} (VARCHAR(60)). */
    private static final int MANUFACTURER_REF_MAX_LENGTH = Product.MANUFACTURER_REF_MAX_LENGTH;
    /** Longitud de {@code store_product_links.store_sku} (VARCHAR(100)). */
    private static final int STORE_CODE_MAX_LENGTH = 100;

    /** La identidad de la oferta, o nulo si no trae referencia ni código: sin eso no hay identidad. */
    public static ReferenceIdentity of(ScrapedOffer offer) {
        String reference = ManufacturerReference.normalize(offer.getStoreSku());
        if (reference == null || reference.isEmpty() || reference.length() > STORE_CODE_MAX_LENGTH) {
            return null;
        }
        Map<String, String> fields = parseReason(offer.getReason());
        String brand = offer.getBrandName() == null || offer.getBrandName().isBlank()
                ? null : offer.getBrandName().trim();
        boolean brandPublished = PUBLISHED_BRAND.equals(fields.get("brand_src"));
        boolean global = brand != null
                && MANUFACTURER_SOURCE.equals(fields.get("src"))
                && reference.length() <= MANUFACTURER_REF_MAX_LENGTH;
        String manufacturerRef = global ? displayReference(fields.get("ref_raw"), reference) : null;
        return new ReferenceIdentity(reference, manufacturerRef, brand, brandPublished, global);
    }

    public boolean hasBrand() {
        return brandName != null;
    }

    /**
     * La referencia como la publica la tienda ("0 986 494 525"), si normaliza a la misma y cabe;
     * si no, la normalizada. La columna generada {@code manufacturer_ref_norm} da lo mismo en ambos casos.
     */
    private static String displayReference(String raw, String reference) {
        if (raw != null) {
            String trimmed = raw.trim();
            if (!trimmed.isEmpty() && trimmed.length() <= MANUFACTURER_REF_MAX_LENGTH
                    && reference.equals(ManufacturerReference.normalize(trimmed))) {
                return trimmed;
            }
        }
        return reference;
    }

    /**
     * Lee {@code clave=valor} separados por {@code |}. Un motivo ausente o con otro formato (una
     * oferta reencolada a mano, cuyo motivo ya era el rechazo anterior) deja los campos vacíos, y la
     * oferta cae en la identidad local: la opción que nunca une piezas de dos tiendas por error.
     */
    static Map<String, String> parseReason(String reason) {
        Map<String, String> fields = new HashMap<>();
        if (reason == null) {
            return fields;
        }
        for (String part : reason.split("\\|")) {
            int equals = part.indexOf('=');
            if (equals > 0) {
                fields.putIfAbsent(part.substring(0, equals).trim(), part.substring(equals + 1).trim());
            }
        }
        return fields;
    }
}
