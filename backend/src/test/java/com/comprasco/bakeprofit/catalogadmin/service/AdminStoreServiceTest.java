package com.comprasco.bakeprofit.catalogadmin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.catalog.entity.Category;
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
 * Administración de tiendas: delega en el servicio existente, devuelve la vista del panel (HT-26, D2)
 * y anota el historial de cambios (D5).
 */
@ExtendWith(MockitoExtension.class)
class AdminStoreServiceTest {

    @Mock
    private StoreService storeService;
    @Mock
    private StoreRepository storeRepository;
    @Mock
    private CatalogRelationsRepository relations;
    @Mock
    private CatalogAuditService audit;

    private AdminStoreService service;
    private Store store;

    @BeforeEach
    void setUp() {
        service = new AdminStoreService(storeService, storeRepository, relations, audit);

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

        verify(audit).record(CatalogEntityType.STORE, 3L, "D1", AdminAction.CREATE,
                "nombre: (vacío) → «D1»; sección: (vacío) → «Supermercado»");
    }

    @Test
    void modificarDelegaYAnotaLosCamposQueCambiaron() {
        when(storeService.findById(3L)).thenReturn(store);
        doAnswer(invocation -> {
            store.setName("D1 Express");
            return null;
        }).when(storeService).update(3L, "D1 Express", 1L);

        AdminStoreResponse response = service.update(3L, "D1 Express", 1L);

        assertThat(response.name()).isEqualTo("D1 Express");
        verify(storeService).update(3L, "D1 Express", 1L);
        verify(audit).record(CatalogEntityType.STORE, 3L, "D1 Express", AdminAction.UPDATE,
                "nombre: «D1» → «D1 Express»");
    }

    @Test
    void modificarSinCambiosNoAnotaNada() {
        when(storeService.findById(3L)).thenReturn(store);

        service.update(3L, "D1", 1L);

        verify(storeService).update(3L, "D1", 1L);
        verifyNoInteractions(audit);
    }

    @Test
    void activarYDesactivarDelegan() {
        when(storeService.findById(3L)).thenReturn(store);

        service.activate(3L);
        service.deactivate(3L);

        verify(storeService).activateStore(3L);
        verify(storeService).deactivateStore(3L);
        verify(audit).record(CatalogEntityType.STORE, 3L, "D1", AdminAction.ACTIVATE, null);
        verify(audit).record(CatalogEntityType.STORE, 3L, "D1", AdminAction.DEACTIVATE, null);
    }

    @Test
    void storeSinRelacionesSeEliminaYSeConfirmaEnLaBase() {
        when(storeService.findById(3L)).thenReturn(store);
        when(relations.relationsOfStore(store.getId())).thenReturn(List.of(
                new RelationCount("a", "as", 0L), new RelationCount("b", "bs", 0L)));

        service.delete(store.getId());

        InOrder order = inOrder(storeRepository);
        order.verify(storeRepository).delete(store);
        order.verify(storeRepository).flush();
        verify(audit).record(CatalogEntityType.STORE, 3L, "D1", AdminAction.DELETE, null);
    }

    @Test
    void storeConRelacionesNoSeEliminaYElMensajeDiceCualesYCuantas() {
        when(storeService.findById(3L)).thenReturn(store);
        when(relations.relationsOfStore(store.getId())).thenReturn(List.of(
                new RelationCount("precio", "precios", 120L),
                new RelationCount("objetivo de scraping", "objetivos de scraping", 3L)));

        assertThatThrownBy(() -> service.delete(store.getId()))
                .isInstanceOf(EntityInUseException.class)
                .hasMessageContaining("la tienda 'D1'")
                .hasMessageContaining("120 precios")
                .hasMessageContaining("3 objetivos de scraping")
                .hasMessageContaining(" y 3 objetivos de scraping")
                .hasMessageContaining("Desactívala");
        verify(storeRepository, never()).delete(any(Store.class));
        verifyNoInteractions(audit);
    }

    @Test
    void laLlaveForaneaDeLaBaseEsLaSegundaBarreraDeLaStore() {
        when(storeService.findById(3L)).thenReturn(store);
        when(relations.relationsOfStore(store.getId())).thenReturn(List.of());
        doThrow(new DataIntegrityViolationException("fk")).when(storeRepository).flush();

        assertThatThrownBy(() -> service.delete(store.getId()))
                .isInstanceOf(EntityInUseException.class)
                .hasMessageContaining("registros asociados")
                .hasMessageContaining("D1");
        verifyNoInteractions(audit);
    }
}