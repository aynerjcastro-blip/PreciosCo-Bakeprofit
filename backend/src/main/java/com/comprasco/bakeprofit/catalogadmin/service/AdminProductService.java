package com.comprasco.bakeprofit.catalogadmin.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.catalog.dto.ProductRequest;
import com.comprasco.bakeprofit.catalog.dto.ProductResponse;
import com.comprasco.bakeprofit.catalog.entity.Brand;
import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.catalog.repository.ProductRepository;
import com.comprasco.bakeprofit.catalog.service.BrandService;
import com.comprasco.bakeprofit.catalog.service.ProductService;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminProductResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;
import com.comprasco.bakeprofit.catalogadmin.entity.CatalogEntityType;
import com.comprasco.bakeprofit.catalogadmin.exception.EntityInUseException;
import com.comprasco.bakeprofit.catalogadmin.repository.CatalogRelationsRepository;

/**
 * Administración de productos desde el panel (HT-26, RF67). Las reglas de identidad (GTIN, marca más
 * referencia, contenido neto) y de categoría viven en {@link ProductService}, que este servicio llama.
 * Es el lugar donde D4 (eliminar), D5 (historial) y D6 (conteos) se suman sin tocar el servicio
 * público. D3: no deja asignar una marca desactivada (409).
 */
@Service
@Transactional(readOnly = true)
public class AdminProductService {

    private final ProductService productService;
    private final BrandService brandService;
    private final ProductRepository productRepository;
    private final CatalogRelationsRepository relations;
    private final CatalogAuditService audit;

    public AdminProductService(ProductService productService, BrandService brandService,
            ProductRepository productRepository, CatalogRelationsRepository relations,
            CatalogAuditService audit) {
        this.productService = productService;
        this.brandService = brandService;
        this.productRepository = productRepository;
        this.relations = relations;
        this.audit = audit;
    }

    /** Detalle (D6): con los conteos de sus relaciones. */
    public AdminProductResponse findById(Long id) {
        Product product = productService.findById(id);
        return AdminProductResponse.from(product, relations.relationsOfProduct(id));
    }

    @Transactional
    public AdminProductResponse create(ProductRequest request) {
        ensureBrandAssignable(request, null);
        ProductResponse created = productService.create(request);
        AdminProductResponse response = findById(created.id());
        audit.record(CatalogEntityType.PRODUCT, response.id(), response.name(), AdminAction.CREATE,
                created(response));
        return response;
    }

    /** Anota los campos que cambiaron con su valor anterior y el nuevo; sin cambios no anota nada. */
    @Transactional
    public AdminProductResponse update(Long id, ProductRequest request) {
        Product current = productService.findById(id);
        // La vista es un registro inmutable: guarda cómo estaba antes de que el servicio modifique la entidad
        AdminProductResponse before = AdminProductResponse.from(current);
        ensureBrandAssignable(request, current.getBrand());
        productService.update(id, request);
        AdminProductResponse after = findById(id);
        String details = changed(before, after);
        if (details != null) {
            audit.record(CatalogEntityType.PRODUCT, id, after.name(), AdminAction.UPDATE, details);
        }
        return after;
    }

    @Transactional
    public void activate(Long id) {
        String name = productService.findById(id).getName();
        productService.activateProduct(id);
        audit.record(CatalogEntityType.PRODUCT, id, name, AdminAction.ACTIVATE, null);
    }

    @Transactional
    public void deactivate(Long id) {
        String name = productService.findById(id).getName();
        productService.deactivateProduct(id);
        audit.record(CatalogEntityType.PRODUCT, id, name, AdminAction.DEACTIVATE, null);
    }

    /**
     * D4: borrado físico, solo si nada lo referencia (precios, seguimientos, calificaciones con sus
     * comentarios, notificaciones y vínculos de SKU). Si algo lo referencia, 409 con qué y cuántas son,
     * y la sugerencia de desactivarlo; la llave foránea de la base es la segunda barrera. Las búsquedas
     * de HU-46 se van con el producto (cascada en la base) y product_savings es una vista. El historial
     * solo se anota si el borrado se hizo.
     */
    @Transactional
    public void delete(Long id) {
        Product product = productService.findById(id);
        String name = product.getName();
        List<RelationCount> blockers = RelationCount.blocking(relations.relationsOfProduct(id));
        if (!blockers.isEmpty()) {
            throw new EntityInUseException(EntityInUseException.Kind.PRODUCT, name, blockers);
        }
        try {
            productRepository.delete(product);
            productRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new EntityInUseException(EntityInUseException.Kind.PRODUCT, name);
        }
        audit.record(CatalogEntityType.PRODUCT, id, name, AdminAction.DELETE, null);
    }

    // D3: una marca desactivada no se asigna; si el producto ya la tenía, se puede seguir editando
    private void ensureBrandAssignable(ProductRequest request, Brand currentBrand) {
        if (request.brandName() != null) {
            brandService.ensureAssignable(request.brandName(), currentBrand == null ? null : currentBrand.getId());
        }
    }

    // Con qué se creó el producto: los campos de identidad que tiene
    private static String created(AdminProductResponse after) {
        return CatalogAuditDetails.create()
                .change("nombre", null, after.name())
                .change("presentación", null, after.unit())
                .change("categoría", null, after.categoryName())
                .change("marca", null, after.brandName())
                .change("EAN", null, after.ean())
                .change("contenido neto", null, after.netContent())
                .change("unidad base", null, after.unitBase())
                .change("referencia del fabricante", null, after.manufacturerRef())
                .build();
    }

    private static String changed(AdminProductResponse before, AdminProductResponse after) {
        return CatalogAuditDetails.create()
                .change("nombre", before.name(), after.name())
                .change("presentación", before.unit(), after.unit())
                .change("categoría", before.categoryName(), after.categoryName())
                .change("marca", before.brandName(), after.brandName())
                .change("EAN", before.ean(), after.ean())
                .change("contenido neto", before.netContent(), after.netContent())
                .change("unidad base", before.unitBase(), after.unitBase())
                .change("referencia del fabricante", before.manufacturerRef(), after.manufacturerRef())
                .build();
    }
}