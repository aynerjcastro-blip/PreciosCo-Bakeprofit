package com.comprasco.bakeprofit.catalogadmin.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.catalog.dto.ProductRequest;
import com.comprasco.bakeprofit.catalog.dto.ProductResponse;
import com.comprasco.bakeprofit.catalog.entity.Brand;
import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.catalog.repository.ProductRepository;
import com.comprasco.bakeprofit.catalog.service.BrandService;
import com.comprasco.bakeprofit.catalog.service.ProductService;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminProductResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;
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

    public AdminProductService(ProductService productService, BrandService brandService,
            ProductRepository productRepository, CatalogRelationsRepository relations) {
        this.productService = productService;
        this.brandService = brandService;
        this.productRepository = productRepository;
        this.relations = relations;
    }

    public AdminProductResponse findById(Long id) {
        return AdminProductResponse.from(productService.findById(id));
    }

    @Transactional
    public AdminProductResponse create(ProductRequest request) {
        ensureBrandAssignable(request, null);
        ProductResponse created = productService.create(request);
        return findById(created.id());
    }

    @Transactional
    public AdminProductResponse update(Long id, ProductRequest request) {
        Product current = productService.findById(id);
        ensureBrandAssignable(request, current.getBrand());
        productService.update(id, request);
        return findById(id);
    }

    @Transactional
    public void activate(Long id) {
        productService.activateProduct(id);
    }

    @Transactional
    public void deactivate(Long id) {
        productService.deactivateProduct(id);
    }

    /**
     * D4: borrado físico, solo si nada lo referencia (precios, seguimientos, calificaciones con sus
     * comentarios, notificaciones y vínculos de SKU). Si algo lo referencia, 409 con qué y cuántas son,
     * y la sugerencia de desactivarlo; la llave foránea de la base es la segunda barrera. Las búsquedas
     * de HU-46 se van con el producto (cascada en la base) y product_savings es una vista.
     */
    @Transactional
    public void delete(Long id) {
        Product product = productService.findById(id);
        List<RelationCount> blockers = RelationCount.blocking(relations.relationsOfProduct(id));
        if (!blockers.isEmpty()) {
            throw new EntityInUseException(EntityInUseException.Kind.PRODUCT, product.getName(), blockers);
        }
        try {
            productRepository.delete(product);
            productRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new EntityInUseException(EntityInUseException.Kind.PRODUCT, product.getName());
        }
    }

    // D3: una marca desactivada no se asigna; si el producto ya la tenía, se puede seguir editando
    private void ensureBrandAssignable(ProductRequest request, Brand currentBrand) {
        if (request.brandName() != null) {
            brandService.ensureAssignable(request.brandName(), currentBrand == null ? null : currentBrand.getId());
        }
    }
}