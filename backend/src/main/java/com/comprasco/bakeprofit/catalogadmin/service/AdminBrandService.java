package com.comprasco.bakeprofit.catalogadmin.service;

import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.catalog.entity.Brand;
import com.comprasco.bakeprofit.catalog.exception.BrandInUseException;
import com.comprasco.bakeprofit.catalog.repository.BrandRepository;
import com.comprasco.bakeprofit.catalog.service.BrandService;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminBrandResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminBrandSearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.repository.AdminBrandSpecifications;
import com.comprasco.bakeprofit.catalogadmin.repository.CatalogRelationsRepository;

/**
 * Administración de marcas desde el panel (HT-26, RF43). Las reglas de nombre único y de borrado
 * viven en {@link BrandService}; aquí se suman el listado paginado (D7), los conteos de productos
 * (D6) y la regla de eliminar solo sin relaciones (D4). D5 (historial) se suma en los métodos de
 * escritura, dentro de la misma transacción.
 */
@Service
@Transactional(readOnly = true)
public class AdminBrandService {

    public static final int MAX_PAGE_SIZE = 50;

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("registrationDate"), Sort.Order.desc("id"));

    private final BrandService brandService;
    private final BrandRepository brandRepository;
    private final CatalogRelationsRepository relations;

    public AdminBrandService(BrandService brandService, BrandRepository brandRepository,
            CatalogRelationsRepository relations) {
        this.brandService = brandService;
        this.brandRepository = brandRepository;
        this.relations = relations;
    }

    /**
     * De la más reciente a la más antigua, activas e inactivas. La página mínima es 0 y un tamaño
     * fuera de rango se ajusta entre 1 y {@link #MAX_PAGE_SIZE}.
     */
    public PagedModel<AdminBrandResponse> search(AdminBrandSearchCriteria criteria, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                NEWEST_FIRST);

        Page<Brand> found = brandRepository.findAll(AdminBrandSpecifications.matching(criteria), pageable);
        List<Long> ids = found.getContent().stream().map(Brand::getId).toList();
        Map<Long, Long> productCounts = relations.countProductsByBrands(ids);
        return new PagedModel<>(found.map(
                brand -> AdminBrandResponse.from(brand, productCounts.getOrDefault(brand.getId(), 0L))));
    }

    public AdminBrandResponse findById(Long id) {
        return toResponse(brandService.findById(id));
    }

    @Transactional
    public AdminBrandResponse create(String name) {
        return toResponse(brandService.create(name));
    }

    @Transactional
    public AdminBrandResponse rename(Long id, String name) {
        return toResponse(brandService.rename(id, name));
    }

    @Transactional
    public void activate(Long id) {
        brandService.activate(id);
    }

    @Transactional
    public void deactivate(Long id) {
        brandService.deactivate(id);
    }

    /**
     * D4: solo se elimina una marca sin productos. Si los tiene, 409 con cuántos son y la sugerencia
     * de desactivarla; la llave foránea de la base es la segunda barrera.
     */
    @Transactional
    public void delete(Long id) {
        Brand brand = brandService.findById(id);
        long products = relations.countProductsByBrand(id);
        if (products > 0) {
            throw new BrandInUseException(brand.getName(), products);
        }
        brandService.delete(id);
    }

    private AdminBrandResponse toResponse(Brand brand) {
        return AdminBrandResponse.from(brand, relations.countProductsByBrand(brand.getId()));
    }
}
