package com.comprasco.bakeprofit.catalogadmin.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.catalog.entity.UnitBase;
import com.comprasco.bakeprofit.catalog.util.Gtin;

/**
 * Producto tal como lo ve el administrador en el panel (HT-26, RF67). A diferencia de la respuesta
 * pública, trae el id de la categoría y de la marca, si exige fórmula médica y la fecha de registro,
 * que el formulario de edición necesita; no trae precios ni ofertas. El EAN se muestra como en el
 * empaque (sin el 0 inicial del GTIN-14). En el detalle (D6) trae los conteos de sus relaciones.
 *
 * @param relations lo que referencia al producto: precios, seguimientos, calificaciones, etc.
 */
public record AdminProductResponse(
        Long id,
        String name,
        String unit,
        Boolean active,
        Boolean requiresPrescription,
        Long categoryId,
        String categoryName,
        Long brandId,
        String brandName,
        String ean,
        BigDecimal netContent,
        UnitBase unitBase,
        String manufacturerRef,
        LocalDateTime registrationDate,
        List<RelationCount> relations,
        String imageUrl) {

    public AdminProductResponse {
        relations = List.copyOf(relations);
    }

    /** Vista sin conteos: lo que el historial (D5) necesita para comparar antes y después. */
    public static AdminProductResponse from(Product product) {
        return from(product, List.of());
    }

    /**
     * La misma fila con la foto del producto (la del precio vigente más barato que tenga foto). Solo la
     * usa el listado del panel; el historial y el detalle no la necesitan.
     */
    public AdminProductResponse withImageUrl(String url) {
        return new AdminProductResponse(id, name, unit, active, requiresPrescription, categoryId, categoryName,
                brandId, brandName, ean, netContent, unitBase, manufacturerRef, registrationDate, relations, url);
    }

    public static AdminProductResponse from(Product product, List<RelationCount> relations) {
        return new AdminProductResponse(
                product.getId(),
                product.getName(),
                product.getUnit(),
                product.getActive(),
                product.getRequiresPrescription(),
                product.getCategory().getId(),
                product.getCategory().getName(),
                product.getBrand() != null ? product.getBrand().getId() : null,
                product.getBrand() != null ? product.getBrand().getName() : null,
                Gtin.toDisplay(product.getEan()),
                product.getNetContent(),
                product.getUnitBase(),
                product.getManufacturerRef(),
                product.getRegistrationDate(),
                relations,
                null);
    }
}