package com.comprasco.bakeprofit.catalogadmin.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.catalogadmin.dto.AdminStoreResponse;
import com.comprasco.bakeprofit.store.dto.StoreResponse;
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

    public AdminStoreService(StoreService storeService) {
        this.storeService = storeService;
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
}