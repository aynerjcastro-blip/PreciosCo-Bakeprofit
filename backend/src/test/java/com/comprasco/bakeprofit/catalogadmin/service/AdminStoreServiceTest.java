package com.comprasco.bakeprofit.catalogadmin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.comprasco.bakeprofit.catalog.entity.Category;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminStoreResponse;
import com.comprasco.bakeprofit.store.dto.StoreResponse;
import com.comprasco.bakeprofit.store.entity.Store;
import com.comprasco.bakeprofit.store.service.StoreService;

/** Administración de tiendas: delega en el servicio existente y devuelve la vista del panel (HT-26, D2). */
@ExtendWith(MockitoExtension.class)
class AdminStoreServiceTest {

    @Mock
    private StoreService storeService;

    private AdminStoreService service;
    private Store store;

    @BeforeEach
    void setUp() {
        service = new AdminStoreService(storeService);

        Category root = new Category();
        root.setId(1L);
        root.setName("Supermercado");

        store = new Store();
        store.setId(3L);
        store.setName("D1");
        store.setCategory(root);
    }

    @Test
    void consultaDevuelveLaVistaDelPanelConSuSeccion() {
        when(storeService.findById(3L)).thenReturn(store);

        AdminStoreResponse response = service.findById(3L);

        assertThat(response.id()).isEqualTo(3L);
        assertThat(response.name()).isEqualTo("D1");
        assertThat(response.active()).isTrue();
        assertThat(response.categoryId()).isEqualTo(1L);
        assertThat(response.categoryName()).isEqualTo("Supermercado");
        assertThat(response.registrationDate()).isNotNull();
    }

    @Test
    void crearDelegaYDevuelveLaTiendaRegistrada() {
        when(storeService.create("D1", 1L)).thenReturn(new StoreResponse(3L, "D1", "Supermercado"));
        when(storeService.findById(3L)).thenReturn(store);

        AdminStoreResponse response = service.create("D1", 1L);

        assertThat(response.id()).isEqualTo(3L);
        InOrder order = inOrder(storeService);
        order.verify(storeService).create("D1", 1L);
        order.verify(storeService).findById(3L);
    }

    @Test
    void modificarDelegaYDevuelveLaTiendaActualizada() {
        when(storeService.findById(3L)).thenReturn(store);

        AdminStoreResponse response = service.update(3L, "D1", 1L);

        assertThat(response.name()).isEqualTo("D1");
        verify(storeService).update(3L, "D1", 1L);
    }

    @Test
    void activarYDesactivarDelegan() {
        service.activate(3L);
        service.deactivate(3L);

        verify(storeService).activateStore(3L);
        verify(storeService).deactivateStore(3L);
    }
}