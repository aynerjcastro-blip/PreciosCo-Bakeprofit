package com.comprasco.bakeprofit.catalogadmin.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.catalogadmin.dto.AdminStoreResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;
import com.comprasco.bakeprofit.catalogadmin.exception.EntityInUseException;
import com.comprasco.bakeprofit.catalogadmin.repository.CatalogRelationsRepository;
import com.comprasco.bakeprofit.store.dto.StoreResponse;
import com.comprasco.bakeprofit.store.entity.Store;
import com.comprasco.bakeprofit.store.repository.StoreRepository;
import com.comprasco.bakeprofit.store.service.StoreService;

/**
 * Administración de tiendas desde el panel (HT-26, RF67). Las reglas (nombre único, sección raíz
 * activa) viven en {@link StoreService}, que este servicio llama. Es el lugar donde D4 (eliminar), D5
 * (historial) y D6 (conteos) se suman sin tocar el servicio público.
 */
@Service
@Transactional(readOnly = true)
public class AdminStoreService {

    private final StoreService storeService;
    private final StoreRepository storeRepository;
    private final CatalogRelationsRepository relations;

    public AdminStoreService(StoreService storeService, StoreRepository storeRepository,
            CatalogRelationsRepository relations) {
        this.storeService = storeService;
        this.storeRepository = storeRepository;
        this.relations = relations;
    }

    public AdminStoreResponse findById(Long id) {
        return AdminStoreResponse.from(storeService.findById(id));
    }

    @Transactional
    public AdminStoreResponse create(String name, Long categoryId) {
        StoreResponse created = storeService.create(name, categoryId);
        return findById(created.id());
    }

    @Transactional
    public AdminStoreResponse update(Long id, String name, Long categoryId) {
        storeService.update(id, name, categoryId);
        return findById(id);
    }

    @Transactional
    public void activate(Long id) {
        storeService.activateStore(id);
    }

    @Transactional
    public void deactivate(Long id) {
        storeService.deactivateStore(id);
    }

    /**
     * D4: borrado físico, solo si nada la referencia (precios, calificaciones, notificaciones, objetivos
     * y ofertas de scraping, y las tablas de equivalencias de SKU). Si algo la referencia, 409 con qué
     * y cuántas son, y la sugerencia de desactivarla; la llave foránea de la base es la segunda barrera.
     */
    @Transactional
    public void delete(Long id) {
        Store store = storeService.findById(id);
        List<RelationCount> blockers = RelationCount.blocking(relations.relationsOfStore(id));
        if (!blockers.isEmpty()) {
            throw new EntityInUseException(EntityInUseException.Kind.STORE, store.getName(), blockers);
        }
        try {
            storeRepository.delete(store);
            storeRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new EntityInUseException(EntityInUseException.Kind.STORE, store.getName());
        }
    }
}
