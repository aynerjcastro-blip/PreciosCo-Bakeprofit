package com.comprasco.bakeprofit.catalogadmin.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminStoreResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;
import com.comprasco.bakeprofit.catalogadmin.entity.CatalogEntityType;
import com.comprasco.bakeprofit.catalogadmin.exception.EntityInUseException;
import com.comprasco.bakeprofit.catalogadmin.repository.CatalogRelationsRepository;
import com.comprasco.bakeprofit.store.dto.StoreResponse;
import com.comprasco.bakeprofit.store.entity.Store;
import com.comprasco.bakeprofit.store.repository.StoreRepository;
import com.comprasco.bakeprofit.store.service.StoreService;

/**
 * Administración de tiendas desde el panel (HT-26, RF67). Las reglas (nombre único, sección raíz
 * activa) viven en {@link StoreService}, que este servicio llama. Es el lugar donde D4 (eliminar), D5
 * (historial) y D6 (conteos y avisos) se suman sin tocar el servicio público.
 */
@Service
@Transactional(readOnly = true)
public class AdminStoreService {

    private final StoreService storeService;
    private final StoreRepository storeRepository;
    private final CatalogRelationsRepository relations;
    private final CatalogAuditService audit;

    public AdminStoreService(StoreService storeService, StoreRepository storeRepository,
            CatalogRelationsRepository relations, CatalogAuditService audit) {
        this.storeService = storeService;
        this.storeRepository = storeRepository;
        this.relations = relations;
        this.audit = audit;
    }

    /** Detalle (D6): con los conteos de sus relaciones y el aviso de renombre si tiene objetivos de scraping. */
    public AdminStoreResponse findById(Long id) {
        return detail(storeService.findById(id));
    }

    @Transactional
    public AdminStoreResponse create(String name, Long categoryId) {
        StoreResponse created = storeService.create(name, categoryId);
        AdminStoreResponse response = findById(created.id());
        audit.record(CatalogEntityType.STORE, response.id(), response.name(), AdminAction.CREATE,
                CatalogAuditDetails.create()
                        .change("nombre", null, response.name())
                        .change("sección", null, response.categoryName())
                        .build());
        return response;
    }

    /** Anota los campos que cambiaron con su valor anterior y el nuevo; sin cambios no anota nada. */
    @Transactional
    public AdminStoreResponse update(Long id, String name, Long categoryId) {
        // La vista es un registro inmutable: guarda cómo estaba antes de que el servicio modifique la entidad
        AdminStoreResponse before = AdminStoreResponse.from(storeService.findById(id));
        storeService.update(id, name, categoryId);
        AdminStoreResponse after = findById(id);
        String details = CatalogAuditDetails.create()
                .change("nombre", before.name(), after.name())
                .change("sección", before.categoryName(), after.categoryName())
                .build();
        if (details != null) {
            audit.record(CatalogEntityType.STORE, id, after.name(), AdminAction.UPDATE, details);
        }
        return after;
    }

    @Transactional
    public void activate(Long id) {
        String name = storeService.findById(id).getName();
        storeService.activateStore(id);
        audit.record(CatalogEntityType.STORE, id, name, AdminAction.ACTIVATE, null);
    }

    @Transactional
    public void deactivate(Long id) {
        String name = storeService.findById(id).getName();
        storeService.deactivateStore(id);
        audit.record(CatalogEntityType.STORE, id, name, AdminAction.DEACTIVATE, null);
    }

    /**
     * D4: borrado físico, solo si nada la referencia (precios, calificaciones, notificaciones, objetivos
     * y ofertas de scraping, y las tablas de equivalencias de SKU). Si algo la referencia, 409 con qué
     * y cuántas son, y la sugerencia de desactivarla; la llave foránea de la base es la segunda barrera.
     * El historial solo se anota si el borrado se hizo.
     */
    @Transactional
    public void delete(Long id) {
        Store store = storeService.findById(id);
        String name = store.getName();
        List<RelationCount> blockers = RelationCount.blocking(relations.relationsOfStore(id));
        if (!blockers.isEmpty()) {
            throw new EntityInUseException(EntityInUseException.Kind.STORE, name, blockers);
        }
        try {
            storeRepository.delete(store);
            storeRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new EntityInUseException(EntityInUseException.Kind.STORE, name);
        }
        audit.record(CatalogEntityType.STORE, id, name, AdminAction.DELETE, null);
    }

    /** D6: los scrapers buscan la tienda por nombre; con objetivos de scraping, renombrarla los apagaría. */
    private AdminStoreResponse detail(Store store) {
        List<RelationCount> counts = relations.relationsOfStore(store.getId());
        long targets = RelationCount.totalOf(counts, RelationCount.SCRAPE_TARGET);
        List<String> warnings = targets > 0 ? List.of(CatalogWarnings.storeRename(targets)) : List.of();
        return AdminStoreResponse.from(store, counts, warnings);
    }
}