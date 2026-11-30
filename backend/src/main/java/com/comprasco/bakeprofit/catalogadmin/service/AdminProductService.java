package com.comprasco.bakeprofit.catalogadmin.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.catalog.dto.ProductRequest;
import com.comprasco.bakeprofit.catalog.dto.ProductResponse;
import com.comprasco.bakeprofit.catalog.entity.Brand;
import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.catalog.service.BrandService;
import com.comprasco.bakeprofit.catalog.service.ProductService;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminProductResponse;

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

    public AdminProductService(ProductService productService, BrandService brandService) {
        this.productService = productService;
        this.brandService = brandService;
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

    // D3: una marca desactivada no se asigna; si el producto ya la tenía, se puede seguir editando
    private void ensureBrandAssignable(ProductRequest request, Brand currentBrand) {
        if (request.brandName() != null) {
            brandService.ensureAssignable(request.brandName(), currentBrand == null ? null : currentBrand.getId());
        }
    }
}