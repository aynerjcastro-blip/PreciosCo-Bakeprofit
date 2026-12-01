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

import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.catalog.entity.Brand;
import com.comprasco.bakeprofit.catalog.exception.BrandInUseException;
import com.comprasco.bakeprofit.catalog.repository.BrandRepository;
import com.comprasco.bakeprofit.catalog.service.BrandService;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminBrandResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminBrandSearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.entity.CatalogEntityType;
import com.comprasco.bakeprofit.catalogadmin.repository.AdminBrandSpecifications;
import com.comprasco.bakeprofit.catalogadmin.repository.CatalogRelationsRepository;

/**
 * Administración de marcas desde el panel (HT-26, RF43). Las reglas de nombre único y de borrado
 * viven en {@link BrandService}; aquí se suman el listado paginado (D7), los conteos y el aviso de
 * renombre (D6), la regla de eliminar solo sin relaciones (D4) y el historial de cambios (D5), que se
 * anota en la misma transacción de cada escritura.
 */
@Service
@Transactional(readOnly = true)
public class AdminBrandService {

    public static final int MAX_PAGE_SIZE = 50;

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("registrationDate"), Sort.Order.desc("id"));

    private final BrandService brandService;
    private final BrandRepository brandRepository;
    private final CatalogRelationsRepository relations;
    private final CatalogAuditService audit;

    public AdminBrandService(BrandService brandService, BrandRepository brandRepository,
            CatalogRelationsRepository relations, CatalogAuditService audit) {
        this.brandService = brandService;
        this.brandRepository = brandRepository;
        this.relations = relations;
        this.audit = audit;
    }

    /**
     * De la más reciente a la más antigua, activas e inactivas. La página mínima es 0 y un tamaño
     * fuera de rango se ajusta entre 1 y {@link #MAX_PAGE_SIZE}. Las filas no traen avisos: solo el detalle.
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
        Brand created = brandService.create(name);
        audit.record(CatalogEntityType.BRAND, created.getId(), created.getName(), AdminAction.CREATE,
                CatalogAuditDetails.create().change("nombre", null, created.getName()).build());
        return toResponse(created);
    }

    /** Anota el nombre anterior y el nuevo; si el nombre quedó igual, no hay nada que anotar. */
    @Transactional
    public AdminBrandResponse rename(Long id, String name) {
        // La entidad es la misma instancia que el servicio modifica: el nombre anterior se guarda antes
        String previousName = brandService.findById(id).getName();
        Brand renamed = brandService.rename(id, name);
        String details = CatalogAuditDetails.create().change("nombre", previousName, renamed.getName()).build();
        if (details != null) {
            audit.record(CatalogEntityType.BRAND, id, renamed.getName(), AdminAction.UPDATE, details);
        }
        return toResponse(renamed);
    }

    @Transactional
    public void activate(Long id) {
        Brand brand = brandService.findById(id);
        brandService.activate(id);
        audit.record(CatalogEntityType.BRAND, id, brand.getName(), AdminAction.ACTIVATE, null);
    }

    @Transactional
    public void deactivate(Long id) {
        Brand brand = brandService.findById(id);
        brandService.deactivate(id);
        audit.record(CatalogEntityType.BRAND, id, brand.getName(), AdminAction.DEACTIVATE, null);
    }

    /**
     * D4: solo se elimina una marca sin productos. Si los tiene, 409 con cuántos son y la sugerencia
     * de desactivarla; la llave foránea de la base es la segunda barrera. El historial solo se anota
     * si el borrado se hizo.
     */
    @Transactional
    public void delete(Long id) {
        Brand brand = brandService.findById(id);
        String name = brand.getName();
        long products = relations.countProductsByBrand(id);
        if (products > 0) {
            throw new BrandInUseException(name, products);
        }
        brandService.delete(id);
        audit.record(CatalogEntityType.BRAND, id, name, AdminAction.DELETE, null);
    }

    /** D6: con productos, el panel avisa antes de renombrar porque el procesador compara la marca por nombre. */
    private AdminBrandResponse toResponse(Brand brand) {
        long products = relations.countProductsByBrand(brand.getId());
        List<String> warnings = products > 0 ? List.of(CatalogWarnings.brandRename(products)) : List.of();
        return AdminBrandResponse.from(brand, products, warnings);
    }
}